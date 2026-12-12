package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.dto.VendorOrderLineResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;
import com.redstack.bazaar.repository.OrderItemRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import com.redstack.bazaar.service.invoice.InvoiceBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Transactional checkout (F8) and the atomic guarantees around it (F9/F10).
 *
 * <p>The entire {@link #checkout} runs in one transaction: stock is reduced,
 * the order and its lines are saved and the invoice is generated together. If
 * any product is missing or out of stock — or a concurrent checkout wins the
 * race for the last unit — nothing is committed.</p>
 */
@Service
public class OrderService {

    /** Upper bound on the combined quantity of a single product in one order. */
    private static final long MAX_QUANTITY_PER_PRODUCT = 10_000;

    private final CustomerOrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;
    private final OrderItemRepository orderItemRepository;
    private final AppUserRepository appUserRepository;
    private final VendorProfileRepository vendorProfileRepository;
    private final ProductService productService;
    private final InvoiceService invoiceService;

    public OrderService(CustomerOrderRepository orderRepository,
                        InvoiceRepository invoiceRepository,
                        OrderItemRepository orderItemRepository,
                        AppUserRepository appUserRepository,
                        VendorProfileRepository vendorProfileRepository,
                        ProductService productService,
                        InvoiceService invoiceService) {
        this.orderRepository = orderRepository;
        this.invoiceRepository = invoiceRepository;
        this.orderItemRepository = orderItemRepository;
        this.appUserRepository = appUserRepository;
        this.vendorProfileRepository = vendorProfileRepository;
        this.productService = productService;
        this.invoiceService = invoiceService;
    }

    /**
     * Place an order for the given customer.
     *
     * @throws ResponseStatusException 404 if a product does not exist,
     *                                 409 if stock is insufficient or a
     *                                 concurrent checkout took the last unit
     */
    @Transactional
    public OrderResponse checkout(String customerEmail, OrderRequest request) {
        Map<UUID, Integer> quantities = consolidate(request.items());

        CustomerOrder order = new CustomerOrder(customerEmail);

        // Update stock rows in product-id order so that concurrent checkouts and
        // cancellations cannot deadlock. Order lines keep the request order.
        Map<UUID, Product> products = new HashMap<>();
        quantities.keySet().stream()
                .sorted()
                .forEach(id -> products.put(id, productService.adjustStock(id, -quantities.get(id))));

        for (Map.Entry<UUID, Integer> entry : quantities.entrySet()) {
            int quantity = entry.getValue();
            Product product = products.get(entry.getKey());

            BigDecimal unitPrice = product.getPrice();
            BigDecimal lineSubtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            // Round per line so the invoice totals equal the sum of the stored lines.
            BigDecimal lineFee = productService.calculateExtraFee(product.getCategory(), lineSubtotal)
                    .setScale(InvoiceBuilder.MONEY_SCALE, InvoiceBuilder.ROUNDING);
            UUID vendorId = (product.getVendor() != null) ? product.getVendor().getId() : null;

            order.addItem(new OrderItem(
                    product.getId(),
                    vendorId,
                    product.getName(),
                    product.getCategory(),
                    quantity,
                    unitPrice,
                    lineFee
            ));
        }

        order = orderRepository.save(order);
        Invoice invoice = invoiceService.generateFor(order);

        return OrderMapper.toOrderResponse(order, invoice);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(String customerEmail) {
        return orderRepository.findByCustomerEmailOrderByCreatedAtDesc(customerEmail)
                .stream()
                .map(this::toResponseWithInvoice)
                .toList();
    }

    /** Every order in the system, newest first (admin view). */
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponseWithInvoice)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId, String requesterEmail, boolean isAdmin) {
        CustomerOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (!isAdmin && !order.getCustomerEmail().equalsIgnoreCase(requesterEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your order");
        }
        return toResponseWithInvoice(order);
    }

    /**
     * The authenticated vendor's own sold lines (issue #4). Returns only lines
     * for products this vendor owns — never the buyer's e-mail or invoice.
     */
    @Transactional(readOnly = true)
    public List<VendorOrderLineResponse> getVendorLines(String vendorEmail) {
        AppUser user = appUserRepository.findByEmail(vendorEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
        VendorProfile vendor = vendorProfileRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Vendor profile not found"));

        return orderItemRepository
                .findByVendorIdAndOrder_StatusNotOrderByOrder_CreatedAtDesc(
                        vendor.getId(), OrderStatus.CANCELLED)
                .stream()
                .map(OrderMapper::toVendorLine)
                .toList();
    }

    private OrderResponse toResponseWithInvoice(CustomerOrder order) {
        Invoice invoice = invoiceRepository.findByOrder_Id(order.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Order " + order.getId() + " has no invoice"));
        return OrderMapper.toOrderResponse(order, invoice);
    }

    /**
     * Merge duplicate product IDs into a single quantity, preserving order.
     *
     * <p>Quantities are summed as {@code long} so repeated lines can never
     * overflow {@code int} into a negative value (which would bypass the stock
     * check and increase inventory). The combined quantity must land in
     * {@code 1..}{@value #MAX_QUANTITY_PER_PRODUCT}, otherwise the request is
     * rejected before any stock is touched.</p>
     */
    private Map<UUID, Integer> consolidate(List<OrderItemRequest> items) {
        Map<UUID, Long> totals = new LinkedHashMap<>();

        for (OrderItemRequest item : items) {
            if (item.quantity() <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Quantity must be positive");
            }

            long total;

            try {
                total = Math.addExact(
                        totals.getOrDefault(item.productId(), 0L),
                        (long) item.quantity()
                );
            } catch (ArithmeticException e) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Combined quantity overflow");
            }

            if (total > MAX_QUANTITY_PER_PRODUCT) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Maximum quantity per product is " + MAX_QUANTITY_PER_PRODUCT);
            }

            totals.put(item.productId(), total);
        }

        Map<UUID, Integer> quantities = new LinkedHashMap<>();
        totals.forEach((id, total) -> quantities.put(id, total.intValue()));

        return quantities;
    }
}

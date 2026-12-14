package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;

@Service
public class OrderStatusService {

    private final CustomerOrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;
    private final ProductService productService;

    public OrderStatusService(
            CustomerOrderRepository orderRepository,
            InvoiceRepository invoiceRepository,
            ProductService productService) {
        this.orderRepository = orderRepository;
        this.invoiceRepository = invoiceRepository;
        this.productService = productService;
    }

    @Transactional
    public OrderResponse updateStatus(UUID orderId, OrderStatus targetStatus) {

        // Lock the order before checking its current status.
        CustomerOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (targetStatus == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Target status is required");
        }

        OrderStatus currentStatus = order.getStatus();

        boolean validTransition = switch (currentStatus) {
            case PLACED ->
                    targetStatus == OrderStatus.PAID
                            || targetStatus == OrderStatus.CANCELLED;

            case PAID ->
                    targetStatus == OrderStatus.SHIPPED
                            || targetStatus == OrderStatus.CANCELLED;

            case SHIPPED ->
                    targetStatus == OrderStatus.DELIVERED;

            case DELIVERED, CANCELLED -> false;
        };

        if (!validTransition) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid order status transition: "
                            + currentStatus + " -> " + targetStatus);
        }

        if (targetStatus == OrderStatus.CANCELLED) {
            restoreStock(order);
        }

        return saveWithStatus(orderId, order, targetStatus);
    }

    /**
     * Cancel a customer's own order while it has not shipped, returning every
     * line to stock. The whole order is cancelled; the invoice is left untouched
     * as the historical record.
     *
     * <p>The order row is locked before its owner and status are checked, so of
     * two simultaneous cancellations only the first restores stock.</p>
     *
     * @throws ResponseStatusException 404 if the order does not exist,
     *                                 403 if it belongs to someone else,
     *                                 409 if it can no longer be cancelled or
     *                                 stock changed concurrently
     */
    @Transactional
    public OrderResponse cancelOwnOrder(UUID orderId, String customerEmail) {

        CustomerOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        if (!order.getCustomerEmail().equalsIgnoreCase(customerEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your order");
        }

        OrderStatus currentStatus = order.getStatus();

        if (currentStatus != OrderStatus.PLACED && currentStatus != OrderStatus.PAID) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    currentStatus == OrderStatus.CANCELLED
                            ? "This order is already cancelled"
                            : "This order can no longer be cancelled because it is "
                                    + currentStatus.name().toLowerCase(Locale.ROOT));
        }

        restoreStock(order);

        return saveWithStatus(orderId, order, OrderStatus.CANCELLED);
    }

    /**
     * Return every line to stock, in the same product-id order checkout uses, so
     * concurrent transactions cannot deadlock on product rows.
     */
    private void restoreStock(CustomerOrder order) {
        order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getProductId))
                .forEach(item -> productService.adjustStock(
                        item.getProductId(),
                        item.getQuantity()));
    }

    private OrderResponse saveWithStatus(UUID orderId, CustomerOrder order, OrderStatus status) {
        order.setStatus(status);

        CustomerOrder savedOrder = orderRepository.save(order);

        // Map to DTO while the transaction and persistence context are active.
        Invoice invoice = invoiceRepository.findByOrder_Id(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Order " + orderId + " has no invoice"));

        return OrderMapper.toOrderResponse(savedOrder, invoice);
    }
}

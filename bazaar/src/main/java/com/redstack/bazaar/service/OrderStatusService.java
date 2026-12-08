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

            case DELIVERED, CANCELLED, COMPLETED -> false;
        };

        if (!validTransition) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid order status transition: "
                            + currentStatus + " -> " + targetStatus);
        }

        // Restore stock when cancelling, in the same product-id order checkout
        // uses, so concurrent transactions cannot deadlock on product rows.
        if (targetStatus == OrderStatus.CANCELLED) {
            order.getItems().stream()
                    .sorted(Comparator.comparing(OrderItem::getProductId))
                    .forEach(item -> productService.adjustStock(
                            item.getProductId(),
                            item.getQuantity()));
        }

        order.setStatus(targetStatus);

        CustomerOrder savedOrder = orderRepository.save(order);

        // Map to DTO while the transaction and persistence context are active.
        Invoice invoice = invoiceRepository.findByOrder_Id(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Order " + orderId + " has no invoice"));

        return OrderMapper.toOrderResponse(savedOrder, invoice);
    }
}

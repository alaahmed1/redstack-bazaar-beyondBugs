package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.InvoiceResponse;
import com.redstack.bazaar.dto.OrderLineResponse;
import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.dto.VendorOrderLineResponse;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;

import java.util.List;

/** Maps order / invoice entities to their response DTOs. */
final class OrderMapper {

    private OrderMapper() {
    }

    static OrderLineResponse toLine(OrderItem item) {
        return new OrderLineResponse(
                item.getProductId(),
                item.getProductName(),
                item.getCategory(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getLineSubtotal(),
                item.getLineFee()
        );
    }

    static List<OrderLineResponse> toLines(CustomerOrder order) {
        return order.getItems().stream().map(OrderMapper::toLine).toList();
    }

    static VendorOrderLineResponse toVendorLine(OrderItem item) {
        return new VendorOrderLineResponse(
                item.getOrder().getId(),
                item.getOrder().getCreatedAt(),
                item.getProductId(),
                item.getProductName(),
                item.getCategory(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getLineSubtotal(),
                item.getLineFee(),
                item.getOrder().getStatus()
        );
    }

    static OrderResponse toOrderResponse(CustomerOrder order, Invoice invoice) {
        return new OrderResponse(
                order.getId(),
                order.getCustomerEmail(),
                order.getStatus(),
                order.getCreatedAt(),
                toLines(order),
                invoice.getInvoiceNumber(),
                invoice.getSubtotal(),
                invoice.getFeesTotal(),
                invoice.getVatTotal(),
                invoice.getGrandTotal()
        );
    }

    static InvoiceResponse toInvoiceResponse(Invoice invoice) {
        CustomerOrder order = invoice.getOrder();
        return new InvoiceResponse(
                invoice.getInvoiceNumber(),
                order.getId(),
                invoice.getCustomerEmail(),
                invoice.getIssuedAt(),
                toLines(order),
                invoice.getSubtotal(),
                invoice.getFeesTotal(),
                invoice.getVatTotal(),
                invoice.getGrandTotal(),
                invoice.getFilePath()
        );
    }
}

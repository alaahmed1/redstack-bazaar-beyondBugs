package com.redstack.bazaar.dto;

import com.redstack.bazaar.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Result of a checkout (or a single-order lookup), including the money summary. */
public record OrderResponse(
        UUID orderId,
        String customerEmail,
        OrderStatus status,
        Instant createdAt,
        List<OrderLineResponse> items,
        String invoiceNumber,
        BigDecimal subtotal,
        BigDecimal feesTotal,
        BigDecimal vatTotal,
        BigDecimal grandTotal
) {
}

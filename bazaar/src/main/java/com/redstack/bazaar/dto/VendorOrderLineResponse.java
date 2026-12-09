package com.redstack.bazaar.dto;

import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.enums.Category;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A single sold line shown to the vendor who owns the product.
 *
 * <p>Deliberately excludes the customer's e-mail and the invoice: a vendor sees
 * only their own product lines, not the buyer's full order.</p>
 */
public record VendorOrderLineResponse(
        UUID orderId,
        Instant orderedAt,
        UUID productId,
        String productName,
        Category category,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineSubtotal,
        BigDecimal lineFee,
        OrderStatus orderStatus
) {
}

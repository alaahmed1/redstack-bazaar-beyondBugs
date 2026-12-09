package com.redstack.bazaar.dto;

import com.redstack.bazaar.enums.Category;

import java.math.BigDecimal;
import java.util.UUID;

/** A single priced line in an order / invoice response. */
public record OrderLineResponse(
        UUID productId,
        String productName,
        Category category,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineSubtotal,
        BigDecimal lineFee
) {
}

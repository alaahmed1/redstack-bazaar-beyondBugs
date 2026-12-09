package com.redstack.bazaar.dto;

import java.util.UUID;

/** A product that is running out. */
public record LowStockProductResponse(
        UUID productId,
        String name,
        int stock
) {
}

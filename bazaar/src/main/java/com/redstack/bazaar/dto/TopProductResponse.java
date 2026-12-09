package com.redstack.bazaar.dto;

import java.util.UUID;

/** One row of the best-sellers report. */
public record TopProductResponse(
        UUID productId,
        String productName,
        Long quantitySold
) {
}

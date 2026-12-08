package com.redstack.bazaar.service.category;

import com.redstack.bazaar.entity.Product;
import java.math.BigDecimal;

public class FurnitureRule extends BaseCategoryRule {

    @Override
    public void validate(Product product) {

        requirePositivePrice(product);

        // Check furniture material
        if (product.getMaterial() == null ||
                product.getMaterial().isBlank()) {

            throw new IllegalArgumentException("Material is required");
        }
    }

    // Add 5 OMR per order line
    @Override
    public BigDecimal extraFee(BigDecimal price) {
        return new BigDecimal("5");
    }
}
package com.redstack.bazaar.service.category;

import com.redstack.bazaar.entity.Product;
import java.math.BigDecimal;

public abstract class BaseCategoryRule implements CategoryRule {

    // Check that the price is positive
    protected void requirePositivePrice(Product product) {

        if (product.getPrice() == null ||
                product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException("Price must be positive");
        }
    }
}
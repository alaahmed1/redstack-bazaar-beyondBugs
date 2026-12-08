package com.redstack.bazaar.service.category;

import com.redstack.bazaar.entity.Product;
import java.math.BigDecimal;

public class ToysRule extends BaseCategoryRule {

    @Override
    public void validate(Product product) {

        requirePositivePrice(product);

        // Check minimum age
        if (product.getMinAge() == null ||
                product.getMinAge() < 0 ||
                product.getMinAge() > 18) {

            throw new IllegalArgumentException("Age must be between 0 and 18");
        }
    }

    // No extra fee for toys
    @Override
    public BigDecimal extraFee(BigDecimal price) {
        return BigDecimal.ZERO;
    }
}
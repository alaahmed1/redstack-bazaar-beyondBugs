package com.redstack.bazaar.service.category;

import com.redstack.bazaar.entity.Product;
import java.math.BigDecimal;

public class ElectronicsRule extends BaseCategoryRule {

    @Override
    public void validate(Product product) {

        requirePositivePrice(product);

        // Check warranty duration
        if (product.getWarrantyMonths() == null ||
                product.getWarrantyMonths() < 1) {

            throw new IllegalArgumentException("Warranty must be at least 1 month");
        }
    }

    // Add 2% extra fee
    @Override
    public BigDecimal extraFee(BigDecimal price) {
        return price.multiply(new BigDecimal("0.02"));
    }
}
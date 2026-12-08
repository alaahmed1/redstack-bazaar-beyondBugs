package com.redstack.bazaar.service.category;

import com.redstack.bazaar.entity.Product;
import java.math.BigDecimal;
import java.util.List;

public class ClothesRule extends BaseCategoryRule {

    @Override
    public void validate(Product product) {

        requirePositivePrice(product);

        // Check allowed sizes
        List<String> sizes = List.of("XS", "S", "M", "L", "XL", "XXL");

        if (product.getSize() == null ||
                !sizes.contains(product.getSize())) {

            throw new IllegalArgumentException("Invalid clothing size");
        }
    }

    // No extra fee for clothes
    @Override
    public BigDecimal extraFee(BigDecimal price) {
        return BigDecimal.ZERO;
    }
}
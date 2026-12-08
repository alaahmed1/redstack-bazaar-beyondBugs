package com.redstack.bazaar.service.category;

import com.redstack.bazaar.entity.Product;
import java.math.BigDecimal;

public interface CategoryRule {

    // Validate product details
    void validate(Product product);

    // Calculate extra fee
    BigDecimal extraFee(BigDecimal price);
}
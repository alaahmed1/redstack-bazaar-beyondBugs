package com.redstack.bazaar.dto;

import com.redstack.bazaar.enums.Category;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Revenue of one category in OMR, three decimals.
 * {@code revenue = itemsRevenue + lineFees}; VAT is not revenue and is excluded.
 */
public record CategoryRevenueResponse(
        Category category,
        Long quantitySold,
        BigDecimal itemsRevenue,
        BigDecimal lineFees,
        BigDecimal revenue
) {
    public CategoryRevenueResponse(Category category, Long quantitySold,
                                   BigDecimal itemsRevenue, BigDecimal lineFees) {
        this(category, quantitySold,
                itemsRevenue.setScale(3, RoundingMode.HALF_UP),
                lineFees.setScale(3, RoundingMode.HALF_UP),
                itemsRevenue.add(lineFees).setScale(3, RoundingMode.HALF_UP));
    }
}

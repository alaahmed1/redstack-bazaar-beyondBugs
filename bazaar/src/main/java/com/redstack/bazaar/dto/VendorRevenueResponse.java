package com.redstack.bazaar.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Revenue of one vendor in OMR, three decimals.
 * {@code revenue = itemsRevenue + lineFees}; VAT is not revenue and is excluded.
 */
public record VendorRevenueResponse(
        UUID vendorId,
        String shopName,
        Long quantitySold,
        BigDecimal itemsRevenue,
        BigDecimal lineFees,
        BigDecimal revenue
) {
    public VendorRevenueResponse(UUID vendorId, String shopName, Long quantitySold,
                                 BigDecimal itemsRevenue, BigDecimal lineFees) {
        this(vendorId, shopName, quantitySold,
                itemsRevenue.setScale(3, RoundingMode.HALF_UP),
                lineFees.setScale(3, RoundingMode.HALF_UP),
                itemsRevenue.add(lineFees).setScale(3, RoundingMode.HALF_UP));
    }
}

package com.redstack.bazaar.service.invoice;

import java.math.BigDecimal;

/**
 * Immutable money breakdown produced by {@link InvoiceBuilder}.
 * All amounts are already rounded to OMR's 3 decimal places.
 */
public record InvoiceCalculation(
        BigDecimal subtotal,
        BigDecimal feesTotal,
        BigDecimal vatTotal,
        BigDecimal grandTotal
) {
}

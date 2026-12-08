package com.redstack.bazaar.service.invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Chained builder that accumulates order lines and produces the final
 * {@link InvoiceCalculation} (F11 money math).
 *
 * <p>Rules:</p>
 * <ul>
 *   <li>Money is rounded to {@value #MONEY_SCALE} decimals (OMR) with HALF_UP.</li>
 *   <li>subtotal = Σ line subtotals (unit price × qty).</li>
 *   <li>feesTotal = Σ per-line category fees.</li>
 *   <li>VAT = {@value #VAT_PERCENT}% of (subtotal + fees).</li>
 *   <li>grandTotal = subtotal + fees + VAT.</li>
 * </ul>
 *
 * <p>This class has no Spring or JPA dependencies, so it is unit-testable in
 * isolation.</p>
 */
public class InvoiceBuilder {

    /** OMR uses 3 decimal places (1 OMR = 1000 baisa). */
    public static final int MONEY_SCALE = 3;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final String VAT_PERCENT = "5";
    public static final BigDecimal VAT_RATE = new BigDecimal("0.05");

    private BigDecimal subtotal = BigDecimal.ZERO;
    private BigDecimal feesTotal = BigDecimal.ZERO;

    /**
     * Add one order line to the running totals.
     *
     * @param lineSubtotal unit price × quantity for this line
     * @param lineFee      the category fee for this line
     * @return this builder, for chaining
     */
    public InvoiceBuilder addLine(BigDecimal lineSubtotal, BigDecimal lineFee) {
        if (lineSubtotal == null || lineFee == null) {
            throw new IllegalArgumentException("line amounts must not be null");
        }
        this.subtotal = this.subtotal.add(lineSubtotal);
        this.feesTotal = this.feesTotal.add(lineFee);
        return this;
    }

    /** Compute the rounded invoice totals. */
    public InvoiceCalculation build() {
        BigDecimal sub = scale(subtotal);
        BigDecimal fees = scale(feesTotal);
        BigDecimal vat = scale(sub.add(fees).multiply(VAT_RATE));
        BigDecimal grand = scale(sub.add(fees).add(vat));
        return new InvoiceCalculation(sub, fees, vat, grand);
    }

    private BigDecimal scale(BigDecimal value) {
        return value.setScale(MONEY_SCALE, ROUNDING);
    }
}

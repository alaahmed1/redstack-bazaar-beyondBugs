package com.redstack.bazaar.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Admin correction of a scan's recorded unit count (#23). The difference from
 * the original count is applied to product stock via
 * {@code ProductService.adjustStock}, so inventory stays truthful to the
 * corrected scan.
 */
public class ScanCorrectionRequest {

    private static final String NOT_WHOLE = "Enter a whole number, 0 or more";

    // Bound as BigDecimal: an Integer field would silently cut 2.5 down to 2.
    @NotNull(message = "correctedUnits is required")
    @DecimalMin(value = "0", message = NOT_WHOLE)
    @Digits(integer = 20, fraction = 0, message = NOT_WHOLE)
    @DecimalMax(value = "10000", message = "Enter 10,000 units or fewer")
    private BigDecimal correctedUnits;

    public ScanCorrectionRequest() {
    }

    /** Only call on a validated request: the value is then a whole number up to 10,000. */
    public int getCorrectedUnits() {
        return correctedUnits.intValueExact();
    }

    public void setCorrectedUnits(BigDecimal correctedUnits) {
        this.correctedUnits = correctedUnits;
    }
}

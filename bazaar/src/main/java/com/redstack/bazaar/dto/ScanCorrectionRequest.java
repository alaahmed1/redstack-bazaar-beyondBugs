package com.redstack.bazaar.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * Admin correction of a scan's recorded unit count (#23). The difference from
 * the original count is applied to product stock via
 * {@code ProductService.adjustStock}, so inventory stays truthful to the
 * corrected scan.
 */
public class ScanCorrectionRequest {

    @NotNull(message = "correctedUnits is required")
    @Min(value = 0, message = "correctedUnits must be zero or greater")
    private Integer correctedUnits;

    public ScanCorrectionRequest() {
    }

    public Integer getCorrectedUnits() {
        return correctedUnits;
    }

    public void setCorrectedUnits(Integer correctedUnits) {
        this.correctedUnits = correctedUnits;
    }
}

package com.redstack.bazaar.dto;

import com.redstack.bazaar.entity.VendorStatus;
import jakarta.validation.constraints.NotNull;

/** Admin request body for approving or blocking a vendor profile. */
public record UpdateVendorStatusRequest(

        @NotNull(message = "Vendor status is required")
        VendorStatus status
) {
}

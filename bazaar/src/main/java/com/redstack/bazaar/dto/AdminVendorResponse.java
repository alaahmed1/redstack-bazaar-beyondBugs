package com.redstack.bazaar.dto;

import com.redstack.bazaar.entity.VendorStatus;

import java.util.UUID;

/** Safe admin view of a vendor profile after an approval or block. */
public record AdminVendorResponse(
        UUID id,
        UUID userId,
        String email,
        String shopName,
        VendorStatus status
) {
}

package com.redstack.bazaar.dto;

import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorStatus;

import java.util.UUID;

public record MeResponse(
        UUID id,
        String email,
        Role role,
        VendorStatus vendorStatus
) {
}
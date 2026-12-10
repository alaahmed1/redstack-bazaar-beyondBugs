package com.redstack.bazaar.dto;

import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorStatus;

import java.util.UUID;

/** Safe admin view of an account after a role change. */
public record AdminUserResponse(
        UUID id,
        String email,
        Role role,
        VendorStatus vendorStatus
) {
}

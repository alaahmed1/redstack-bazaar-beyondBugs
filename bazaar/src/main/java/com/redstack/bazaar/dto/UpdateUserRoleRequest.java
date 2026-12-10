package com.redstack.bazaar.dto;

import com.redstack.bazaar.entity.Role;
import jakarta.validation.constraints.NotNull;

/** Admin request body for changing an account's role. */
public record UpdateUserRoleRequest(

        @NotNull(message = "Role is required")
        Role role
) {
}

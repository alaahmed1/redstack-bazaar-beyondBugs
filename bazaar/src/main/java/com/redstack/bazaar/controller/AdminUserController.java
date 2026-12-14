package com.redstack.bazaar.controller;

import com.redstack.bazaar.dto.AdminUserResponse;
import com.redstack.bazaar.dto.AdminVendorResponse;
import com.redstack.bazaar.dto.UpdateUserRoleRequest;
import com.redstack.bazaar.dto.UpdateVendorStatusRequest;
import com.redstack.bazaar.service.AdminUserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Admin-only role assignment and vendor approval (F2-F3). */
@RestController
@RequestMapping("/api/admin")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @org.springframework.web.bind.annotation.GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public java.util.List<AdminUserResponse> listUsers() {
        return adminUserService.listUsers();
    }

    @PatchMapping("/users/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminUserResponse updateUserRole(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateUserRoleRequest request,
            org.springframework.security.core.Authentication authentication
    ) {
        return adminUserService.updateUserRole(id, request.role(), authentication.getName());
    }

    @org.springframework.web.bind.annotation.GetMapping("/vendors")
    @PreAuthorize("hasRole('ADMIN')")
    public java.util.List<AdminVendorResponse> listVendors(
            @org.springframework.web.bind.annotation.RequestParam(required = false)
            com.redstack.bazaar.entity.VendorStatus status
    ) {
        return adminUserService.listVendors(status);
    }

    @PatchMapping("/vendors/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public AdminVendorResponse updateVendorStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateVendorStatusRequest request
    ) {
        return adminUserService.updateVendorStatus(id, request.status());
    }
}

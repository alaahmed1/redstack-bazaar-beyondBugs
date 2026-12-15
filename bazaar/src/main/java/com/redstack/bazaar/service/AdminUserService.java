package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.AdminUserResponse;
import com.redstack.bazaar.dto.AdminVendorResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Admin role assignment and vendor approval.
 *
 * <p>A role change is persisted immediately, so the next stateless Basic Auth
 * request loads the new authority from the database. Vendor profiles stay in
 * step with roles: a profile is required before an account can become a
 * vendor, and leaving the VENDOR role blocks the profile so it cannot keep
 * catalog write access.</p>
 */
@Service
public class AdminUserService {

    private final AppUserRepository appUserRepository;
    private final VendorProfileRepository vendorProfileRepository;

    public AdminUserService(
            AppUserRepository appUserRepository,
            VendorProfileRepository vendorProfileRepository
    ) {
        this.appUserRepository = appUserRepository;
        this.vendorProfileRepository = vendorProfileRepository;
    }

    /** Every account, ordered by e-mail, with the vendor status where one exists. */
    @Transactional(readOnly = true)
    public java.util.List<AdminUserResponse> listUsers() {
        java.util.Map<UUID, VendorStatus> vendorStatuses = new java.util.HashMap<>();
        for (VendorProfile profile : vendorProfileRepository.findAll()) {
            vendorStatuses.put(profile.getUser().getId(), profile.getStatus());
        }
        return appUserRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(AppUser::getEmail))
                .map(u -> new AdminUserResponse(
                        u.getId(), u.getEmail(), u.getRole(), vendorStatuses.get(u.getId())))
                .toList();
    }

    /**
     * Role change requested by a signed-in admin. Admins cannot change their own
     * role: they would lose access in the middle of their session.
     */
    @Transactional
    public AdminUserResponse updateUserRole(UUID userId, Role newRole, String actingEmail) {
        AppUser account = findUser(userId);
        if (account.getEmail().equalsIgnoreCase(actingEmail) && newRole != account.getRole()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "You cannot change your own role");
        }
        return updateUserRole(userId, newRole);
    }

    @Transactional
    public AdminUserResponse updateUserRole(UUID userId, Role newRole) {
        if (newRole == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Role is required");
        }

        AppUser account = findUser(userId);

        // Demoting the only admin would leave no one able to reach /api/admin/**.
        // The admin rows stay locked until commit, so a second demotion waits
        // here and then sees the result of the first.
        if (account.getRole() == Role.ADMIN && newRole != Role.ADMIN
                && appUserRepository.findAllByRoleForUpdate(Role.ADMIN).size() <= 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Cannot remove the last administrator");
        }

        VendorProfile profile = vendorProfileRepository.findByUser_Id(userId)
                .orElse(null);

        if (newRole == Role.VENDOR && profile == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Vendor role requires an existing vendor profile");
        }

        if (newRole != Role.VENDOR && profile != null) {
            // The profile can no longer be used for catalog writes.
            profile.setStatus(VendorStatus.BLOCKED);
        }

        account.setRole(newRole);

        return new AdminUserResponse(
                account.getId(),
                account.getEmail(),
                account.getRole(),
                profile == null ? null : profile.getStatus()
        );
    }

    @Transactional
    public AdminVendorResponse updateVendorStatus(UUID vendorId, VendorStatus newStatus) {
        if (newStatus == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Vendor status is required");
        }
        if (newStatus == VendorStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Vendor status must be APPROVED or BLOCKED");
        }

        VendorProfile profile = vendorProfileRepository.findById(vendorId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Vendor not found"));

        if (profile.getUser().getRole() != Role.VENDOR) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Activate the VENDOR role before changing vendor status");
        }

        profile.setStatus(newStatus);

        return toVendorResponse(profile);
    }

    @Transactional(readOnly = true)
    public java.util.List<AdminVendorResponse> listVendors(VendorStatus status) {
        return vendorProfileRepository.findForAdmin(status).stream()
                .map(AdminUserService::toVendorResponse)
                .toList();
    }

    private static AdminVendorResponse toVendorResponse(VendorProfile profile) {
        return new AdminVendorResponse(
                profile.getId(),
                profile.getUser().getId(),
                profile.getUser().getEmail(),
                profile.getShopName(),
                profile.getStatus()
        );
    }

    private AppUser findUser(UUID userId) {
        return appUserRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"));
    }
}

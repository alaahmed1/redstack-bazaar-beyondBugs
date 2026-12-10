package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.AdminUserResponse;
import com.redstack.bazaar.dto.AdminVendorResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private VendorProfileRepository vendorProfileRepository;

    @InjectMocks
    private AdminUserService adminUserService;

    private static AppUser user(Role role) {
        return new AppUser("user-" + UUID.randomUUID() + "@test.local", "hash", role);
    }

    private static VendorProfile vendor(AppUser user, VendorStatus status) {
        VendorProfile profile = new VendorProfile("Test Shop", user);
        profile.setStatus(status);
        return profile;
    }

    private static void assertStatus(Throwable throwable, HttpStatus status) {
        assertThat(throwable)
                .isInstanceOfSatisfying(ResponseStatusException.class, exception ->
                        assertThat(exception.getStatusCode().value())
                                .isEqualTo(status.value()));
    }

    @Test
    void grantsStaffToAnExistingCustomer() {
        AppUser customer = user(Role.CUSTOMER);
        UUID id = UUID.randomUUID();
        when(appUserRepository.findById(id)).thenReturn(Optional.of(customer));

        AdminUserResponse response = adminUserService.updateUserRole(id, Role.STAFF);

        assertThat(response.role()).isEqualTo(Role.STAFF);
        assertThat(response.vendorStatus()).isNull();
        assertThat(customer.getRole()).isEqualTo(Role.STAFF);
    }

    @Test
    void refusesToDemoteTheLastAdmin() {
        AppUser admin = user(Role.ADMIN);
        UUID id = UUID.randomUUID();
        when(appUserRepository.findById(id)).thenReturn(Optional.of(admin));
        when(appUserRepository.findAllByRoleForUpdate(Role.ADMIN)).thenReturn(java.util.List.of(admin));

        assertThatThrownBy(() -> adminUserService.updateUserRole(id, Role.CUSTOMER))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.CONFLICT));
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    void demotesAnAdminWhenAnotherAdminRemains() {
        AppUser admin = user(Role.ADMIN);
        UUID id = UUID.randomUUID();
        when(appUserRepository.findById(id)).thenReturn(Optional.of(admin));
        when(appUserRepository.findAllByRoleForUpdate(Role.ADMIN))
                .thenReturn(java.util.List.of(admin, user(Role.ADMIN)));

        AdminUserResponse response = adminUserService.updateUserRole(id, Role.STAFF);

        assertThat(response.role()).isEqualTo(Role.STAFF);
    }

    @Test
    void rejectsNullRole() {
        assertThatThrownBy(() -> adminUserService.updateUserRole(UUID.randomUUID(), null))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.BAD_REQUEST));
    }

    @Test
    void unknownUserReturns404() {
        UUID id = UUID.randomUUID();
        when(appUserRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminUserService.updateUserRole(id, Role.STAFF))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.NOT_FOUND));
    }

    @Test
    void vendorRoleNeedsAnExistingProfile() {
        AppUser customer = user(Role.CUSTOMER);
        UUID id = UUID.randomUUID();
        when(appUserRepository.findById(id)).thenReturn(Optional.of(customer));
        when(vendorProfileRepository.findByUser_Id(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminUserService.updateUserRole(id, Role.VENDOR))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.BAD_REQUEST));
    }

    @Test
    void leavingVendorRoleBlocksTheProfile() {
        AppUser vendorUser = user(Role.VENDOR);
        VendorProfile profile = vendor(vendorUser, VendorStatus.APPROVED);
        UUID id = UUID.randomUUID();
        when(appUserRepository.findById(id)).thenReturn(Optional.of(vendorUser));
        when(vendorProfileRepository.findByUser_Id(id)).thenReturn(Optional.of(profile));

        AdminUserResponse response = adminUserService.updateUserRole(id, Role.STAFF);

        assertThat(response.role()).isEqualTo(Role.STAFF);
        assertThat(response.vendorStatus()).isEqualTo(VendorStatus.BLOCKED);
        assertThat(profile.getStatus()).isEqualTo(VendorStatus.BLOCKED);
    }

    @Test
    void approvesPendingVendor() {
        AppUser vendorUser = user(Role.VENDOR);
        VendorProfile profile = vendor(vendorUser, VendorStatus.PENDING);
        UUID id = UUID.randomUUID();
        when(vendorProfileRepository.findById(id)).thenReturn(Optional.of(profile));

        AdminVendorResponse response = adminUserService.updateVendorStatus(
                id, VendorStatus.APPROVED);

        assertThat(response.status()).isEqualTo(VendorStatus.APPROVED);
        assertThat(response.shopName()).isEqualTo("Test Shop");
        assertThat(profile.getStatus()).isEqualTo(VendorStatus.APPROVED);
    }

    @Test
    void blocksVendor() {
        AppUser vendorUser = user(Role.VENDOR);
        VendorProfile profile = vendor(vendorUser, VendorStatus.APPROVED);
        UUID id = UUID.randomUUID();
        when(vendorProfileRepository.findById(id)).thenReturn(Optional.of(profile));

        AdminVendorResponse response = adminUserService.updateVendorStatus(
                id, VendorStatus.BLOCKED);

        assertThat(response.status()).isEqualTo(VendorStatus.BLOCKED);
        assertThat(profile.getStatus()).isEqualTo(VendorStatus.BLOCKED);
    }

    @Test
    void rejectsNullVendorStatus() {
        assertThatThrownBy(() -> adminUserService.updateVendorStatus(
                UUID.randomUUID(), null))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.BAD_REQUEST));
    }

    @Test
    void rejectsPendingAsAnAdminStatusChange() {
        assertThatThrownBy(() -> adminUserService.updateVendorStatus(
                UUID.randomUUID(), VendorStatus.PENDING))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.BAD_REQUEST));
    }

    @Test
    void unknownVendorReturns404() {
        UUID id = UUID.randomUUID();
        when(vendorProfileRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminUserService.updateVendorStatus(
                id, VendorStatus.APPROVED))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.NOT_FOUND));
    }

    @Test
    void vendorStatusNeedsAnActiveVendorRole() {
        AppUser customer = user(Role.CUSTOMER);
        VendorProfile profile = vendor(customer, VendorStatus.PENDING);
        UUID id = UUID.randomUUID();
        when(vendorProfileRepository.findById(id)).thenReturn(Optional.of(profile));

        assertThatThrownBy(() -> adminUserService.updateVendorStatus(
                id, VendorStatus.APPROVED))
                .satisfies(throwable -> assertStatus(throwable, HttpStatus.BAD_REQUEST));
    }
}

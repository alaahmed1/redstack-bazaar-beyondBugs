package com.redstack.bazaar;

import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract for admin role assignment and vendor approval, plus the
 * catalog-write gate a vendor status change controls.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminUserApiTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private VendorProfileRepository vendorProfileRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private AppUser createUser(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.local";
        return appUserRepository.saveAndFlush(new AppUser(
                email, passwordEncoder.encode(PASSWORD), role));
    }

    private VendorProfile createVendor(AppUser user) {
        return vendorProfileRepository.saveAndFlush(
                new VendorProfile("Test Shop", user));
    }

    private String basic(String email) {
        String token = email + ":" + PASSWORD;
        return "Basic " + Base64.getEncoder()
                .encodeToString(token.getBytes(StandardCharsets.UTF_8));
    }

    private String productJson(String name) {
        return """
                {
                  "name": "%s",
                  "description": "Created by an admin test",
                  "price": 10.500,
                  "stock": 2,
                  "category": "CLOTHES",
                  "size": "M"
                }
                """.formatted(name);
    }

    @Test
    void adminRoutesReturn401AnonymouslyAnd403ForCustomers() throws Exception {
        AppUser customer = createUser(Role.CUSTOMER);

        mockMvc.perform(patch("/api/admin/users/{id}/role", customer.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"STAFF\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(patch("/api/admin/users/{id}/role", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, basic(customer.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"STAFF\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminGrantsStaffAndTheNextBasicAuthRequestSeesTheNewRole() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        AppUser customer = createUser(Role.CUSTOMER);

        mockMvc.perform(patch("/api/admin/users/{id}/role", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, basic(admin.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"STAFF\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STAFF"));

        mockMvc.perform(get("/api/me")
                        .header(HttpHeaders.AUTHORIZATION, basic(customer.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STAFF"));

        assertThat(appUserRepository.findByEmail(customer.getEmail()).orElseThrow().getRole())
                .isEqualTo(Role.STAFF);
    }

    @Test
    void pendingVendorWritesOnlyAfterApprovalAndLosesWritesWhenBlocked() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        AppUser vendorUser = createUser(Role.VENDOR);
        VendorProfile vendor = createVendor(vendorUser);

        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, basic(vendorUser.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Pending vendor product")))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/admin/vendors/{id}/status", vendor.getId())
                        .header(HttpHeaders.AUTHORIZATION, basic(admin.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, basic(vendorUser.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Approved vendor product")))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/admin/vendors/{id}/status", vendor.getId())
                        .header(HttpHeaders.AUTHORIZATION, basic(admin.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BLOCKED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        mockMvc.perform(post("/api/products")
                        .header(HttpHeaders.AUTHORIZATION, basic(vendorUser.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson("Blocked vendor product")))
                .andExpect(status().isForbidden());

        assertThat(vendor.getStatus()).isEqualTo(VendorStatus.BLOCKED);
    }

    @Test
    void invalidRolePayloadsReturnJson400() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        AppUser customer = createUser(Role.CUSTOMER);

        mockMvc.perform(patch("/api/admin/users/{id}/role", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, basic(admin.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Role is required"));

        mockMvc.perform(patch("/api/admin/users/{id}/role", customer.getId())
                        .header(HttpHeaders.AUTHORIZATION, basic(admin.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"OWNER\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }
}

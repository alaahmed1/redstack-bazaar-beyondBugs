package com.redstack.bazaar;

import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP-level security contract (#2) and the shared error-JSON shape.
 *
 * <p>Drives the real Spring Security filter chain through MockMvc: public
 * routes open, missing credentials give 401, the wrong role gives 403, and a
 * missing resource gives 404 — each error rendered as {@code ApiErrorResponse}.
 * {@code @Transactional} rolls back the users created per test.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiSecurityTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Persist a user with a unique email so parallel/repeat runs never collide. */
    private String createUser(String rawPassword, Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.local";
        appUserRepository.save(new AppUser(email, passwordEncoder.encode(rawPassword), role));
        return email;
    }

    private String basic(String email, String rawPassword) {
        String token = email + ":" + rawPassword;
        return "Basic " + Base64.getEncoder()
                .encodeToString(token.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void publicProductListIsReachableWithoutCredentials() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isOk());
    }

    @Test
    void protectedRouteWithoutCredentialsReturns401Json() throws Exception {
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.path").value("/api/orders"));
    }

    @Test
    void wrongRoleReturns403Json() throws Exception {
        String email = createUser("secret123", Role.CUSTOMER);

        // A customer may not read the vendor-only sales view.
        mockMvc.perform(get("/api/orders/vendor")
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void unknownProductReturns404ErrorJson() throws Exception {
        mockMvc.perform(get("/api/products/" + UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}

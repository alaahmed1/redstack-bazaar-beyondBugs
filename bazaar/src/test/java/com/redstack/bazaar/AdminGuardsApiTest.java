package com.redstack.bazaar;

import com.jayway.jsonpath.JsonPath;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Product;

import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Guards on admin scan corrections and on admins changing their own role. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminGuardsApiTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private AppUser createUser(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.local";
        return appUserRepository.saveAndFlush(new AppUser(email, passwordEncoder.encode(PASSWORD), role));
    }

    private Product createProduct() {
        Product product = new Product();
        product.setName("Guarded product");
        product.setCategory(Category.TOYS);
        product.setPrice(new BigDecimal("1.000"));
        product.setStock(0);
        product.setMinAge(3);
        return productRepository.saveAndFlush(product);
    }

    private ResultActions perform(AppUser user, MockHttpServletRequestBuilder request, String body)
            throws Exception {
        String token = Base64.getEncoder().encodeToString(
                (user.getEmail() + ":" + PASSWORD).getBytes(StandardCharsets.UTF_8));
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Basic " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    /** Scans "bbc" (5 units) into the product and returns the scan id. */
    private String scanFiveUnits(AppUser admin, Product product) throws Exception {
        String body = "{\"productId\":\"%s\",\"sequence\":\"bbc\"}".formatted(product.getId());
        String json = perform(admin, post("/api/inventory/scans"), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unitsAdded").value(5))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.scanId");
    }

    private ResultActions correct(AppUser admin, String scanId, String units) throws Exception {
        return perform(admin, patch("/api/inventory/scans/{id}", scanId),
                "{\"correctedUnits\":%s}".formatted(units));
    }

    private int stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStock();
    }

    @ParameterizedTest
    @CsvSource({
            "2.5,         'Enter a whole number, 0 or more'",
            "2.0,         'Enter a whole number, 0 or more'",
            "-3,          'Enter a whole number, 0 or more'",
            "10001,       'Enter 10,000 units or fewer'",
            "99999999999, 'Enter 10,000 units or fewer'"
    })
    void invalidCorrectionIsRejectedAndChangesNothing(String units, String message) throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        Product product = createProduct();
        String scanId = scanFiveUnits(admin, product);

        correct(admin, scanId, units)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(message));

        assertThat(stockOf(product)).isEqualTo(5);
    }

    @Test
    void correctionAcceptsTheMaximum() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        Product product = createProduct();

        correct(admin, scanFiveUnits(admin, product), "10000").andExpect(status().isOk());

        assertThat(stockOf(product)).isEqualTo(10_000);
    }

    @Test
    void correctionCannotTakeStockBelowZero() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        Product product = createProduct();
        String scanId = scanFiveUnits(admin, product);
        // Most of the scanned units are gone: 2 left, but the correction removes 5.
        product.setStock(2);
        productRepository.saveAndFlush(product);

        correct(admin, scanId, "0").andExpect(status().isConflict());

        assertThat(stockOf(product)).isEqualTo(2);
    }

    @Test
    void adminCannotChangeTheirOwnRole() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        createUser(Role.ADMIN);

        perform(admin, patch("/api/admin/users/{id}/role", admin.getId()), "{\"role\":\"STAFF\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("You cannot change your own role"));

        assertThat(appUserRepository.findById(admin.getId()).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
    }
}

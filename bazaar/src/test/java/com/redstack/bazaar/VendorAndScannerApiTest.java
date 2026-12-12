package com.redstack.bazaar;

import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract for the vendor list, a vendor's own products, scanner
 * permissions and price validation of JSON requests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class VendorAndScannerApiTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private VendorProfileRepository vendorProfileRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private AppUser createUser(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.local";
        return appUserRepository.saveAndFlush(
                new AppUser(email, passwordEncoder.encode(PASSWORD), role));
    }

    private VendorProfile createVendor(VendorStatus vendorStatus) {
        VendorProfile profile = new VendorProfile("Shop " + UUID.randomUUID(), createUser(Role.VENDOR));
        profile.setStatus(vendorStatus);
        return vendorProfileRepository.saveAndFlush(profile);
    }

    private Product createProduct(VendorProfile vendor) {
        Product product = new Product();
        product.setName("Item " + UUID.randomUUID());
        product.setPrice(new BigDecimal("10.000"));
        product.setStock(5);
        product.setCategory(Category.CLOTHES);
        product.setSize("M");
        product.setVendor(vendor);
        return productRepository.saveAndFlush(product);
    }

    private MockHttpServletRequestBuilder as(AppUser user, MockHttpServletRequestBuilder request) {
        String token = user.getEmail() + ":" + PASSWORD;
        return request.header(HttpHeaders.AUTHORIZATION, "Basic "
                + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8)));
    }

    private static String productJson(String price) {
        return """
                {"name":"Priced item","price":%s,"stock":1,"category":"CLOTHES","size":"M"}
                """.formatted(price);
    }

    // ---- price validation over HTTP

    @ParameterizedTest
    @ValueSource(strings = {"1.25", "1.2500", "1.255", "999999999999.999", "\"1.2500\""})
    void acceptsValidJsonPrices(String price) throws Exception {
        AppUser vendor = createVendor(VendorStatus.APPROVED).getUser();

        mockMvc.perform(as(vendor, post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON).content(productJson(price)))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.2555", "0", "-1", "1000000000000", "1e16",
            "1.2500000000000000001", "null", "\"abc\""})
    void rejectsInvalidJsonPrices(String price) throws Exception {
        AppUser vendor = createVendor(VendorStatus.APPROVED).getUser();
        long before = productRepository.count();

        mockMvc.perform(as(vendor, post("/api/products"))
                        .contentType(MediaType.APPLICATION_JSON).content(productJson(price)))
                .andExpect(status().isBadRequest());

        assertThat(productRepository.count()).isEqualTo(before);
    }

    // ---- admin vendor list

    @Test
    void adminListsPendingVendorsAndApprovesOne() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        VendorProfile pending = createVendor(VendorStatus.PENDING);
        VendorProfile approved = createVendor(VendorStatus.APPROVED);
        String byId = "$[?(@.id=='%s')]";

        mockMvc.perform(as(admin, get("/api/admin/vendors").param("status", "PENDING")))
                .andExpect(status().isOk())
                .andExpect(jsonPath(byId.formatted(pending.getId()) + ".email")
                        .value(pending.getUser().getEmail()))
                .andExpect(jsonPath(byId.formatted(approved.getId())).isEmpty());

        mockMvc.perform(as(admin, patch("/api/admin/vendors/{id}/status", pending.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(as(admin, get("/api/admin/vendors")))
                .andExpect(status().isOk())
                .andExpect(jsonPath(byId.formatted(pending.getId()) + ".status").value("APPROVED"))
                .andExpect(jsonPath(byId.formatted(approved.getId())).isNotEmpty());
    }

    @Test
    void vendorListIsAdminOnly() throws Exception {
        mockMvc.perform(get("/api/admin/vendors")).andExpect(status().isUnauthorized());
        for (Role role : new Role[]{Role.CUSTOMER, Role.STAFF, Role.VENDOR}) {
            mockMvc.perform(as(createUser(role), get("/api/admin/vendors")))
                    .andExpect(status().isForbidden());
        }
    }

    // ---- a vendor's own products

    @Test
    void vendorSeesOnlyItsOwnProducts() throws Exception {
        VendorProfile mine = createVendor(VendorStatus.APPROVED);
        Product own = createProduct(mine);
        createProduct(createVendor(VendorStatus.APPROVED));

        mockMvc.perform(as(mine.getUser(), get("/api/products/mine")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(own.getId().toString()));
    }

    @Test
    void vendorCannotChangeAnotherVendorsProduct() throws Exception {
        Product theirs = createProduct(createVendor(VendorStatus.APPROVED));
        AppUser intruder = createVendor(VendorStatus.APPROVED).getUser();

        mockMvc.perform(as(intruder, put("/api/products/{id}", theirs.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content(productJson("1")))
                .andExpect(status().isForbidden());
        mockMvc.perform(as(intruder, delete("/api/products/{id}", theirs.getId())))
                .andExpect(status().isForbidden());

        assertThat(productRepository.findById(theirs.getId())).isPresent();
    }

    @Test
    void ownProductListIsVendorOnly() throws Exception {
        mockMvc.perform(get("/api/products/mine")).andExpect(status().isUnauthorized());
        for (Role role : new Role[]{Role.CUSTOMER, Role.STAFF, Role.ADMIN}) {
            mockMvc.perform(as(createUser(role), get("/api/products/mine")))
                    .andExpect(status().isForbidden());
        }
    }

    // ---- scanner permissions

    @Test
    void decodeIsPublic() throws Exception {
        mockMvc.perform(get("/api/scanner/decode").param("input", "bbc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(5));
        for (Role role : new Role[]{Role.CUSTOMER, Role.VENDOR, Role.STAFF, Role.ADMIN}) {
            mockMvc.perform(as(createUser(role), get("/api/scanner/decode").param("input", "bbc")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0]").value(5));
        }
    }

    @Test
    void missingDecodeInputReturnsCleanErrorJson() throws Exception {
        mockMvc.perform(get("/api/scanner/decode"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Query parameter 'input' is required"));
    }

    @Test
    void decodeRejectsInputEndingInZ() throws Exception {
        for (String input : new String[]{"az", "dz"}) {
            mockMvc.perform(get("/api/scanner/decode").param("input", input))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Incomplete encoded number"));
        }
    }

    @Test
    void onlyAdminCanListUsers() throws Exception {
        mockMvc.perform(as(createUser(Role.ADMIN), get("/api/admin/users")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").exists());
        for (Role role : new Role[]{Role.CUSTOMER, Role.VENDOR, Role.STAFF}) {
            mockMvc.perform(as(createUser(role), get("/api/admin/users")))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void adminCanSubmitScansAndARepeatedReceiptCountsAgain() throws Exception {
        AppUser admin = createUser(Role.ADMIN);
        Product product = createProduct(createVendor(VendorStatus.APPROVED));
        String scan = "{\"productId\":\"%s\",\"sequence\":\"bbc\"}".formatted(product.getId());

        for (int expected : new int[]{10, 15}) {
            mockMvc.perform(as(admin, post("/api/inventory/scans"))
                            .contentType(MediaType.APPLICATION_JSON).content(scan))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.stockNow").value(expected));
        }
    }

    @Test
    void vendorCannotSubmitScans() throws Exception {
        VendorProfile vendor = createVendor(VendorStatus.APPROVED);
        Product product = createProduct(vendor);

        mockMvc.perform(as(vendor.getUser(), post("/api/inventory/scans"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"%s\",\"sequence\":\"bbc\"}".formatted(product.getId())))
                .andExpect(status().isForbidden());

        assertThat(productRepository.findById(product.getId()).orElseThrow().getStock()).isEqualTo(5);
    }
}

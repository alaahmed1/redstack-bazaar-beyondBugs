package com.redstack.bazaar;

import com.jayway.jsonpath.JsonPath;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract for the scanner receipt endpoint POST /api/inventory/scans (#23, F13).
 *
 * <p>Drives the real security filter chain through MockMvc: no credentials give
 * 401, a non-staff user gives 403, a staff user gets 201 and the decoded units
 * added to stock, an invalid barcode or a bodyless request gives 400, a valid
 * zero total records the scan without touching stock, and an unknown product
 * gives 404. {@code @Transactional} rolls back everything created per test.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ScannerApiTest {

    private static final String SCANS = "/api/inventory/scans";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AppUserRepository appUserRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    /** Persist a user with a unique email so parallel/repeat runs never collide. */
    private String createUser(String rawPassword, Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.local";
        appUserRepository.save(new AppUser(email, passwordEncoder.encode(rawPassword), role));
        return email;
    }

    private UUID createProduct(int stock) {
        Product product = new Product();
        product.setName("Scanner Test Item " + UUID.randomUUID());
        product.setDescription("fixture for scanner tests");
        product.setPrice(new BigDecimal("10.000"));
        product.setStock(stock);
        product.setCategory(Category.CLOTHES);
        return productRepository.save(product).getId();
    }

    private String basic(String email, String rawPassword) {
        String token = email + ":" + rawPassword;
        return "Basic " + Base64.getEncoder()
                .encodeToString(token.getBytes(StandardCharsets.UTF_8));
    }

    private String scanJson(UUID productId, String sequence) {
        return "{\"productId\":\"" + productId + "\",\"sequence\":\"" + sequence + "\"}";
    }

    @Test
    void staffScanAddsStockAndReturns201() throws Exception {
        String email = createUser("secret123", Role.STAFF);
        UUID productId = createProduct(5);

        // "abbcc" decodes to [2, 6] = 8 units, so stock 5 -> 13.
        mockMvc.perform(post(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scanJson(productId, "abbcc")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scanId").exists())
                .andExpect(jsonPath("$.boxes.length()").value(2))
                .andExpect(jsonPath("$.boxes[0]").value(2))
                .andExpect(jsonPath("$.boxes[1]").value(6))
                .andExpect(jsonPath("$.unitsAdded").value(8))
                .andExpect(jsonPath("$.stockNow").value(13))
                .andExpect(jsonPath("$.scannedBy").value(email));

        assertThat(productRepository.findById(productId).orElseThrow().getStock())
                .isEqualTo(13);
    }

    @Test
    void scanWithoutCredentialsReturns401() throws Exception {
        mockMvc.perform(post(SCANS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scanJson(UUID.randomUUID(), "aa")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void nonStaffScanReturns403() throws Exception {
        String email = createUser("secret123", Role.CUSTOMER);

        // Valid body, so it is the role and not validation that is rejected.
        mockMvc.perform(post(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scanJson(UUID.randomUUID(), "aa")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void invalidBarcodeReturns400Json() throws Exception {
        String email = createUser("secret123", Role.STAFF);
        UUID productId = createProduct(5);

        // "z" is not a decodable sequence -> IllegalArgumentException -> 400.
        mockMvc.perform(post(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scanJson(productId, "z")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));

        // A rejected scan must not change stock.
        assertThat(productRepository.findById(productId).orElseThrow().getStock())
                .isEqualTo(5);
    }

    @Test
    void missingSequenceReturns400Json() throws Exception {
        String email = createUser("secret123", Role.STAFF);
        UUID productId = createProduct(5);

        mockMvc.perform(post(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + productId + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void zeroTotalScanRecordsWithoutChangingStock() throws Exception {
        String email = createUser("secret123", Role.STAFF);
        UUID productId = createProduct(5);

        // "a_" decodes to [0]: a valid receipt that adds nothing.
        mockMvc.perform(post(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scanJson(productId, "a_")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unitsAdded").value(0))
                .andExpect(jsonPath("$.stockNow").value(5));

        assertThat(productRepository.findById(productId).orElseThrow().getStock())
                .isEqualTo(5);
    }

    @Test
    void unknownProductReturns404Json() throws Exception {
        String email = createUser("secret123", Role.STAFF);

        mockMvc.perform(post(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scanJson(UUID.randomUUID(), "aa")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // --- scan history (read) ---

    private String postScanAndGetId(String email, UUID productId, String sequence) throws Exception {
        String body = mockMvc.perform(post(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scanJson(productId, sequence)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.scanId");
    }

    @Test
    void staffCanFetchScanById() throws Exception {
        String email = createUser("secret123", Role.STAFF);
        UUID productId = createProduct(5);
        String scanId = postScanAndGetId(email, productId, "abbcc");

        mockMvc.perform(get(SCANS + "/" + scanId)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scanId").value(scanId))
                .andExpect(jsonPath("$.productId").value(productId.toString()))
                .andExpect(jsonPath("$.unitsAdded").value(8))
                .andExpect(jsonPath("$.boxes.length()").value(2))
                .andExpect(jsonPath("$.scannedBy").value(email));
    }

    @Test
    void staffCanListScanHistory() throws Exception {
        String email = createUser("secret123", Role.STAFF);
        UUID productId = createProduct(5);
        postScanAndGetId(email, productId, "abbcc");

        mockMvc.perform(get(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.productId=='" + productId + "')]").isNotEmpty());
    }

    @Test
    void adminCanReadScanHistory() throws Exception {
        String email = createUser("secret123", Role.ADMIN);

        mockMvc.perform(get(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123")))
                .andExpect(status().isOk());
    }

    @Test
    void scanHistoryWithoutCredentialsReturns401() throws Exception {
        mockMvc.perform(get(SCANS))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void customerCannotReadScanHistoryReturns403() throws Exception {
        String email = createUser("secret123", Role.CUSTOMER);

        mockMvc.perform(get(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void unknownScanIdReturns404Json() throws Exception {
        String email = createUser("secret123", Role.STAFF);

        mockMvc.perform(get(SCANS + "/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, basic(email, "secret123")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    // --- admin corrections (PATCH) and clearing (DELETE) ---

    @Test
    void adminCanCorrectScanAndStockFollowsTheDelta() throws Exception {
        String staff = createUser("secret123", Role.STAFF);
        String admin = createUser("secret123", Role.ADMIN);
        UUID productId = createProduct(5);

        // Staff receipt adds 8 (abbcc -> [2,6]): stock 5 -> 13.
        String scanId = postScanAndGetId(staff, productId, "abbcc");

        // Admin corrects the count to 3: delta -5, so stock 13 -> 8.
        mockMvc.perform(patch(SCANS + "/" + scanId)
                        .header(HttpHeaders.AUTHORIZATION, basic(admin, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedUnits\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scanId").value(scanId))
                .andExpect(jsonPath("$.unitsAdded").value(3))
                .andExpect(jsonPath("$.boxes.length()").value(1))
                .andExpect(jsonPath("$.boxes[0]").value(3));

        assertThat(productRepository.findById(productId).orElseThrow().getStock())
                .isEqualTo(8);
    }

    @Test
    void adminCanClearScanHistoryWithoutTouchingStock() throws Exception {
        String staff = createUser("secret123", Role.STAFF);
        String admin = createUser("secret123", Role.ADMIN);
        UUID productId = createProduct(5);
        postScanAndGetId(staff, productId, "abbcc"); // stock 5 -> 13

        mockMvc.perform(delete(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(admin, "secret123")))
                .andExpect(status().isNoContent());

        // History is empty, but the stock the scan added stays.
        mockMvc.perform(get(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(admin, "secret123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(productRepository.findById(productId).orElseThrow().getStock())
                .isEqualTo(13);
    }

    @Test
    void staffCannotCorrectScanReturns403() throws Exception {
        String staff = createUser("secret123", Role.STAFF);

        mockMvc.perform(patch(SCANS + "/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, basic(staff, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedUnits\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void staffCannotClearScansReturns403() throws Exception {
        String staff = createUser("secret123", Role.STAFF);

        mockMvc.perform(delete(SCANS)
                        .header(HttpHeaders.AUTHORIZATION, basic(staff, "secret123")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void correctingUnknownScanReturns404() throws Exception {
        String admin = createUser("secret123", Role.ADMIN);

        mockMvc.perform(patch(SCANS + "/" + UUID.randomUUID())
                        .header(HttpHeaders.AUTHORIZATION, basic(admin, "secret123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correctedUnits\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}

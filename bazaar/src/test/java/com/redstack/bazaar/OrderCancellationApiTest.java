package com.redstack.bazaar;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.entity.VendorStatus;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import com.redstack.bazaar.service.OrderService;
import com.redstack.bazaar.service.OrderStatusService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP contract of customer order cancellation: who may cancel, when, what
 * happens to stock, and that the invoice survives unchanged.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "bazaar.invoices.dir=target/cancel-api-invoices/${random.uuid}")
class OrderCancellationApiTest {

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
    private CustomerOrderRepository orderRepository;
    @Autowired
    private InvoiceRepository invoiceRepository;
    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderStatusService orderStatusService;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private AppUser createUser(Role role) {
        String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.local";
        return appUserRepository.saveAndFlush(
                new AppUser(email, passwordEncoder.encode(PASSWORD), role));
    }

    private Product createProduct(int stock, VendorProfile vendor) {
        Product product = new Product();
        product.setName("Item " + UUID.randomUUID());
        product.setPrice(new BigDecimal("10.000"));
        product.setStock(stock);
        product.setCategory(Category.CLOTHES);
        product.setSize("M");
        product.setVendor(vendor);
        return productRepository.saveAndFlush(product);
    }

    private OrderResponse placeOrder(AppUser customer, OrderItemRequest... items) {
        return orderService.checkout(customer.getEmail(), new OrderRequest(Arrays.asList(items)));
    }

    private static OrderItemRequest line(Product product, int quantity) {
        return new OrderItemRequest(product.getId(), quantity);
    }

    private int stockOf(Product product) {
        return productRepository.findById(product.getId()).orElseThrow().getStock();
    }

    private OrderStatus statusOf(OrderResponse order) {
        return orderRepository.findById(order.orderId()).orElseThrow().getStatus();
    }

    private void advance(OrderResponse order, OrderStatus... steps) {
        for (OrderStatus step : steps) {
            orderStatusService.updateStatus(order.orderId(), step);
        }
    }

    private MockHttpServletRequestBuilder as(AppUser user, MockHttpServletRequestBuilder request) {
        String token = user.getEmail() + ":" + PASSWORD;
        return request.header(HttpHeaders.AUTHORIZATION, "Basic "
                + Base64.getEncoder().encodeToString(token.getBytes(StandardCharsets.UTF_8)));
    }

    private static MockHttpServletRequestBuilder cancel(OrderResponse order) {
        return post("/api/orders/{id}/cancel", order.orderId());
    }

    @Test
    void customerCancelsOwnPlacedOrderAndStockReturns() throws Exception {
        AppUser customer = createUser(Role.CUSTOMER);
        Product product = createProduct(10, null);
        OrderResponse order = placeOrder(customer, line(product, 3));
        assertThat(stockOf(product)).isEqualTo(7);

        mockMvc.perform(as(customer, cancel(order)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.invoiceNumber").value(order.invoiceNumber()));

        assertThat(statusOf(order)).isEqualTo(OrderStatus.CANCELLED);
        assertThat(stockOf(product)).isEqualTo(10);
    }

    @Test
    void customerCancelsOwnPaidOrder() throws Exception {
        AppUser customer = createUser(Role.CUSTOMER);
        Product product = createProduct(4, null);
        OrderResponse order = placeOrder(customer, line(product, 4));
        advance(order, OrderStatus.PAID);

        mockMvc.perform(as(customer, cancel(order)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertThat(stockOf(product)).isEqualTo(4);
    }

    @Test
    void everyLineIsRestoredAndNothingElseChanges() throws Exception {
        AppUser customer = createUser(Role.CUSTOMER);
        Product first = createProduct(10, null);
        Product second = createProduct(8, null);
        Product third = createProduct(6, null);
        Product unrelated = createProduct(5, null);
        OrderResponse order = placeOrder(customer, line(first, 1), line(second, 2), line(third, 6));

        mockMvc.perform(as(customer, cancel(order)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(3));

        assertThat(List.of(stockOf(first), stockOf(second), stockOf(third), stockOf(unrelated)))
                .containsExactly(10, 8, 6, 5);
        assertThat(productRepository.findById(first.getId()).orElseThrow().getPrice())
                .isEqualByComparingTo("10.000");
    }

    @Test
    void staffAndAdminCanFetchAnyOrderButOtherCustomerCannot() throws Exception {
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(createUser(Role.CUSTOMER), line(product, 1));

        for (Role role : new Role[]{Role.STAFF, Role.ADMIN}) {
            mockMvc.perform(as(createUser(role), get("/api/orders/{id}", order.orderId())))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(as(createUser(Role.CUSTOMER), get("/api/orders/{id}", order.orderId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminCanListAllOrders() throws Exception {
        Product product = createProduct(5, null);
        placeOrder(createUser(Role.CUSTOMER), line(product, 1));

        mockMvc.perform(as(createUser(Role.ADMIN), get("/api/admin/orders")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));
        for (Role role : new Role[]{Role.CUSTOMER, Role.STAFF, Role.VENDOR}) {
            mockMvc.perform(as(createUser(role), get("/api/admin/orders")))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    void anotherCustomerCannotCancel() throws Exception {
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(createUser(Role.CUSTOMER), line(product, 2));

        mockMvc.perform(as(createUser(Role.CUSTOMER), cancel(order)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Not your order"));

        assertThat(statusOf(order)).isEqualTo(OrderStatus.PLACED);
        assertThat(stockOf(product)).isEqualTo(3);
    }

    @Test
    void unauthenticatedRequestCannotCancel() throws Exception {
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(createUser(Role.CUSTOMER), line(product, 2));

        mockMvc.perform(cancel(order)).andExpect(status().isUnauthorized());

        assertThat(statusOf(order)).isEqualTo(OrderStatus.PLACED);
        assertThat(stockOf(product)).isEqualTo(3);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"VENDOR", "STAFF", "ADMIN"})
    void onlyCustomersMayUseTheCancelEndpoint(Role role) throws Exception {
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(createUser(Role.CUSTOMER), line(product, 2));

        mockMvc.perform(as(createUser(role), cancel(order))).andExpect(status().isForbidden());

        assertThat(statusOf(order)).isEqualTo(OrderStatus.PLACED);
        assertThat(stockOf(product)).isEqualTo(3);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"STAFF", "ADMIN"})
    void staffAndAdminStillCancelThroughTheStatusEndpoint(Role role) throws Exception {
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(createUser(Role.CUSTOMER), line(product, 2));

        mockMvc.perform(as(createUser(role), patch("/api/orders/{id}/status", order.orderId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk());

        assertThat(stockOf(product)).isEqualTo(5);
    }

    @Test
    void shippedOrderCannotBeCancelled() throws Exception {
        assertCannotCancel("because it is shipped", OrderStatus.PAID, OrderStatus.SHIPPED);
    }

    @Test
    void deliveredOrderCannotBeCancelled() throws Exception {
        assertCannotCancel("because it is delivered",
                OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    }

    private void assertCannotCancel(String reason, OrderStatus... steps) throws Exception {
        AppUser customer = createUser(Role.CUSTOMER);
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(customer, line(product, 2));
        advance(order, steps);

        mockMvc.perform(as(customer, cancel(order)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("This order can no longer be cancelled " + reason));

        assertThat(statusOf(order)).isEqualTo(steps[steps.length - 1]);
        assertThat(stockOf(product)).isEqualTo(3);
    }

    @Test
    void secondCancellationIsRejectedAndRestoresNothing() throws Exception {
        AppUser customer = createUser(Role.CUSTOMER);
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(customer, line(product, 2));

        mockMvc.perform(as(customer, cancel(order))).andExpect(status().isOk());
        mockMvc.perform(as(customer, cancel(order)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This order is already cancelled"));

        assertThat(stockOf(product)).isEqualTo(5);
    }

    @Test
    void unknownOrderReturns404() throws Exception {
        mockMvc.perform(as(createUser(Role.CUSTOMER),
                        post("/api/orders/{id}/cancel", UUID.randomUUID())))
                .andExpect(status().isNotFound());
    }

    @Test
    void invoiceStaysAccessibleAndUnchangedAfterCancellation() throws Exception {
        AppUser customer = createUser(Role.CUSTOMER);
        Product product = createProduct(5, null);
        OrderResponse order = placeOrder(customer, line(product, 2));
        Path file = Path.of(invoiceRepository.findByOrder_Id(order.orderId()).orElseThrow().getFilePath());
        byte[] before = Files.readAllBytes(file);
        long invoices = invoiceRepository.count();

        mockMvc.perform(as(customer, cancel(order))).andExpect(status().isOk());

        mockMvc.perform(as(customer, get("/api/orders/{id}/invoice", order.orderId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceNumber").value(order.invoiceNumber()))
                .andExpect(jsonPath("$.grandTotal").value(order.grandTotal().doubleValue()));
        mockMvc.perform(as(customer, get("/api/invoices/{number}/file", order.invoiceNumber())))
                .andExpect(status().isOk());
        assertThat(Files.readAllBytes(file)).isEqualTo(before);
        assertThat(invoiceRepository.count()).isEqualTo(invoices);
    }

    @Test
    void cancelledOrderLeavesVendorSalesAndRevenueReports() throws Exception {
        VendorProfile vendor = new VendorProfile("Shop " + UUID.randomUUID(), createUser(Role.VENDOR));
        vendor.setStatus(VendorStatus.APPROVED);
        vendor = vendorProfileRepository.saveAndFlush(vendor);
        AppUser admin = createUser(Role.ADMIN);
        AppUser customer = createUser(Role.CUSTOMER);
        Product product = createProduct(6, vendor);
        OrderResponse order = placeOrder(customer, line(product, 4));
        advance(order, OrderStatus.PAID);

        mockMvc.perform(as(vendor.getUser(), get("/api/orders/vendor")))
                .andExpect(jsonPath("$.length()").value(1));
        assertThat(body(admin, "/api/admin/reports/revenue/vendors")).contains(vendor.getShopName());
        // 6 in stock minus 4 sold is at the low-stock threshold.
        assertThat(body(admin, "/api/admin/reports/low-stock")).contains(product.getName());

        mockMvc.perform(as(customer, cancel(order))).andExpect(status().isOk());

        mockMvc.perform(as(vendor.getUser(), get("/api/orders/vendor")))
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(body(admin, "/api/admin/reports/revenue/vendors")).doesNotContain(vendor.getShopName());
        assertThat(body(admin, "/api/admin/reports/low-stock")).doesNotContain(product.getName());
        mockMvc.perform(as(customer, get("/api/orders")))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"));
    }

    private String body(AppUser user, String path) throws Exception {
        return mockMvc.perform(as(user, get(path)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}

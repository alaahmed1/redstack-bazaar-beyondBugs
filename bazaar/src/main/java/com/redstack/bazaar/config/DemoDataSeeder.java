package com.redstack.bazaar.config;

import com.redstack.bazaar.dto.ScanRequest;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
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
import com.redstack.bazaar.repository.ScanRecordRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import com.redstack.bazaar.service.ProductService;
import com.redstack.bazaar.service.ScanService;
import com.redstack.bazaar.service.invoice.InvoiceBuilder;
import com.redstack.bazaar.service.invoice.InvoiceCalculation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Seeds the first admin account and, when enabled, a complete local demo
 * marketplace.
 *
 * <p>Every fixture is identified by a stable e-mail or product name, so a
 * restart finds the existing rows instead of duplicating them. Existing demo
 * accounts are never modified: an admin approval or role change made through
 * the API survives the next startup. All fixture passwords come from the
 * environment and are BCrypt-hashed before they are stored.</p>
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    static final String STAFF_EMAIL = "demo.staff@bazaar.test";
    static final String CUSTOMER_EMAIL = "demo.customer@bazaar.test";
    static final String APPROVED_VENDOR_EMAIL = "demo.vendor.approved@bazaar.test";
    static final String PENDING_VENDOR_EMAIL = "demo.vendor.pending@bazaar.test";
    static final String BLOCKED_VENDOR_EMAIL = "demo.vendor.blocked@bazaar.test";

    private static final String SAMPLE_SCAN_SEQUENCE = "bbc";
    private static final String SAMPLE_SCAN_PRODUCT = "Demo Wireless Earbuds";
    private static final String SAMPLE_SCAN_SOURCE_IP = "127.0.0.1";

    /**
     * Five products per category. Two intentionally sit below the low-stock
     * threshold so the admin stock report has something to show.
     */
    private static final List<FixtureProduct> PRODUCTS = List.of(
            new FixtureProduct("Demo Cotton T-Shirt", "Soft everyday cotton T-shirt",
                    Category.CLOTHES, "7.500", 40, "M", null, null, null),
            new FixtureProduct("Demo Denim Jacket", "Classic blue denim jacket",
                    Category.CLOTHES, "24.900", 18, "L", null, null, null),
            new FixtureProduct("Demo Summer Dress", "Light summer dress",
                    Category.CLOTHES, "19.750", 25, "S", null, null, null),
            new FixtureProduct("Demo Wool Scarf", "Warm wool scarf",
                    Category.CLOTHES, "9.900", 4, "M", null, null, null),
            new FixtureProduct("Demo Running Shorts", "Breathable running shorts",
                    Category.CLOTHES, "12.250", 30, "XL", null, null, null),

            new FixtureProduct("Demo Wireless Earbuds", "Bluetooth earbuds with charging case",
                    Category.ELECTRONICS, "18.900", 35, null, 12, null, null),
            new FixtureProduct("Demo Smart Watch", "Fitness smart watch",
                    Category.ELECTRONICS, "49.900", 20, null, 24, null, null),
            new FixtureProduct("Demo Bluetooth Speaker", "Portable Bluetooth speaker",
                    Category.ELECTRONICS, "15.500", 3, null, 12, null, null),
            new FixtureProduct("Demo Laptop Stand", "Adjustable aluminium laptop stand",
                    Category.ELECTRONICS, "22.000", 15, null, 6, null, null),
            new FixtureProduct("Demo USB-C Hub", "Seven-port USB-C hub",
                    Category.ELECTRONICS, "11.750", 28, null, 12, null, null),

            new FixtureProduct("Demo Oak Desk", "Solid oak writing desk",
                    Category.FURNITURE, "89.000", 8, null, null, "Oak", null),
            new FixtureProduct("Demo Study Chair", "Comfortable study chair",
                    Category.FURNITURE, "35.500", 12, null, null, "Plastic", null),
            new FixtureProduct("Demo Bookshelf", "Five-tier pine bookshelf",
                    Category.FURNITURE, "54.000", 6, null, null, "Pine", null),
            new FixtureProduct("Demo Coffee Table", "Walnut coffee table",
                    Category.FURNITURE, "42.750", 10, null, null, "Walnut", null),
            new FixtureProduct("Demo Bedside Cabinet", "Compact MDF bedside cabinet",
                    Category.FURNITURE, "29.900", 14, null, null, "MDF", null),

            new FixtureProduct("Demo Building Blocks", "Colourful building block set",
                    Category.TOYS, "8.500", 50, null, null, null, 4),
            new FixtureProduct("Demo Puzzle Set", "500-piece family puzzle",
                    Category.TOYS, "5.250", 45, null, null, null, 6),
            new FixtureProduct("Demo Remote Car", "Rechargeable remote-control car",
                    Category.TOYS, "14.900", 22, null, null, null, 8),
            new FixtureProduct("Demo Plush Bear", "Soft plush teddy bear",
                    Category.TOYS, "6.750", 60, null, null, null, 0),
            new FixtureProduct("Demo Science Kit", "Beginner science experiment kit",
                    Category.TOYS, "17.500", 16, null, null, null, 10)
    );

    private final AppUserRepository appUserRepository;
    private final VendorProfileRepository vendorProfileRepository;
    private final ProductRepository productRepository;
    private final CustomerOrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;
    private final ScanRecordRepository scanRecordRepository;
    private final ProductService productService;
    private final ScanService scanService;
    private final PasswordEncoder passwordEncoder;

    private final String adminEmail;
    private final String adminPassword;
    private final boolean demoDataEnabled;
    private final String staffPassword;
    private final String customerPassword;
    private final String vendorPassword;

    public DemoDataSeeder(
            AppUserRepository appUserRepository,
            VendorProfileRepository vendorProfileRepository,
            ProductRepository productRepository,
            CustomerOrderRepository orderRepository,
            InvoiceRepository invoiceRepository,
            ScanRecordRepository scanRecordRepository,
            ProductService productService,
            ScanService scanService,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_EMAIL:}") String adminEmail,
            @Value("${ADMIN_PASSWORD:}") String adminPassword,
            @Value("${DEMO_DATA_ENABLED:false}") boolean demoDataEnabled,
            @Value("${DEMO_STAFF_PASSWORD:}") String staffPassword,
            @Value("${DEMO_CUSTOMER_PASSWORD:}") String customerPassword,
            @Value("${DEMO_VENDOR_PASSWORD:}") String vendorPassword
    ) {
        this.appUserRepository = appUserRepository;
        this.vendorProfileRepository = vendorProfileRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.invoiceRepository = invoiceRepository;
        this.scanRecordRepository = scanRecordRepository;
        this.productService = productService;
        this.scanService = scanService;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.demoDataEnabled = demoDataEnabled;
        this.staffPassword = staffPassword;
        this.customerPassword = customerPassword;
        this.vendorPassword = vendorPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        validateConfiguration();
        seedFirstAdmin();

        if (!demoDataEnabled) {
            return;
        }

        AppUser staff = ensureUser(STAFF_EMAIL, staffPassword, Role.STAFF);
        AppUser customer = ensureUser(CUSTOMER_EMAIL, customerPassword, Role.CUSTOMER);
        VendorProfile approvedVendor = ensureVendor(
                APPROVED_VENDOR_EMAIL, "Demo Approved Shop", VendorStatus.APPROVED);
        ensureVendor(PENDING_VENDOR_EMAIL, "Demo Pending Shop", VendorStatus.PENDING);
        ensureVendor(BLOCKED_VENDOR_EMAIL, "Demo Blocked Shop", VendorStatus.BLOCKED);

        List<Product> products = seedProducts(approvedVendor);
        seedOrders(customer, products);
        seedSampleScan(staff, products);

        log.info("Demo data is available for local testing");
    }

    /** Keep the original first-admin behaviour and fail fast on partial demo config. */
    private void validateConfiguration() {
        if (adminEmail.isBlank() != adminPassword.isBlank()) {
            throw new IllegalStateException(
                    "Set both ADMIN_EMAIL and ADMIN_PASSWORD to seed the admin account."
            );
        }

        if (!demoDataEnabled) {
            return;
        }

        if (adminEmail.isBlank()) {
            throw new IllegalStateException(
                    "Set both ADMIN_EMAIL and ADMIN_PASSWORD to seed all demo roles."
            );
        }

        requireFixturePassword("DEMO_STAFF_PASSWORD", staffPassword);
        requireFixturePassword("DEMO_CUSTOMER_PASSWORD", customerPassword);
        requireFixturePassword("DEMO_VENDOR_PASSWORD", vendorPassword);
    }

    private void requireFixturePassword(String key, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Set " + key + " when DEMO_DATA_ENABLED is true.");
        }
    }

    private void seedFirstAdmin() {
        if (adminEmail.isBlank() && adminPassword.isBlank()) {
            return;
        }

        String email = normalizeEmail(adminEmail);
        if (appUserRepository.existsByEmail(email)) {
            return;
        }

        appUserRepository.save(new AppUser(
                email, passwordEncoder.encode(adminPassword), Role.ADMIN));
    }

    private AppUser ensureUser(String email, String password, Role role) {
        String normalizedEmail = normalizeEmail(email);

        return appUserRepository.findByEmail(normalizedEmail)
                .orElseGet(() -> appUserRepository.save(new AppUser(
                        normalizedEmail,
                        passwordEncoder.encode(password),
                        role
                )));
    }

    private VendorProfile ensureVendor(String email, String shopName, VendorStatus status) {
        AppUser user = ensureUser(email, vendorPassword, Role.VENDOR);

        return vendorProfileRepository.findByUser_Id(user.getId())
                .orElseGet(() -> {
                    VendorProfile profile = new VendorProfile(shopName, user);
                    profile.setStatus(status);
                    return vendorProfileRepository.save(profile);
                });
    }

    private List<Product> seedProducts(VendorProfile vendor) {
        List<Product> seeded = new ArrayList<>();

        for (FixtureProduct fixture : PRODUCTS) {
            Product product = productRepository
                    .findByNameAndVendor_Id(fixture.name(), vendor.getId())
                    .orElseGet(() -> productRepository.save(toProduct(fixture, vendor)));
            seeded.add(product);
        }

        return seeded;
    }

    private Product toProduct(FixtureProduct fixture, VendorProfile vendor) {
        Product product = new Product();
        product.setVendor(vendor);
        product.setName(fixture.name());
        product.setDescription(fixture.description());
        product.setPrice(new BigDecimal(fixture.price()));
        product.setStock(fixture.stock());
        product.setCategory(fixture.category());
        product.setSize(fixture.size());
        product.setWarrantyMonths(fixture.warrantyMonths());
        product.setMaterial(fixture.material());
        product.setMinAge(fixture.minAge());
        return product;
    }

    private void seedOrders(AppUser customer, List<Product> products) {
        if (orderRepository.existsByCustomerEmail(customer.getEmail())) {
            return;
        }

        Map<String, Product> byName = products.stream()
                .collect(Collectors.toMap(Product::getName, Function.identity()));

        seedOrder(customer, "DEMO-INV-0001", OrderStatus.DELIVERED, List.of(
                new FixtureLine(byName.get("Demo Cotton T-Shirt"), 2),
                new FixtureLine(byName.get("Demo Wireless Earbuds"), 1),
                new FixtureLine(byName.get("Demo Building Blocks"), 1)
        ));
        seedOrder(customer, "DEMO-INV-0002", OrderStatus.SHIPPED, List.of(
                new FixtureLine(byName.get("Demo Smart Watch"), 1),
                new FixtureLine(byName.get("Demo Oak Desk"), 1)
        ));
        seedOrder(customer, "DEMO-INV-0003", OrderStatus.PAID, List.of(
                new FixtureLine(byName.get("Demo Puzzle Set"), 2),
                new FixtureLine(byName.get("Demo Summer Dress"), 1)
        ));
        seedOrder(customer, "DEMO-INV-0004", OrderStatus.PLACED, List.of(
                new FixtureLine(byName.get("Demo USB-C Hub"), 1),
                new FixtureLine(byName.get("Demo Remote Car"), 1)
        ));
    }

    private void seedOrder(
            AppUser customer,
            String invoiceNumber,
            OrderStatus status,
            List<FixtureLine> lines
    ) {
        CustomerOrder order = new CustomerOrder(customer.getEmail());
        order.setStatus(status);

        InvoiceBuilder builder = new InvoiceBuilder();
        for (FixtureLine line : lines) {
            addLine(order, builder, line);
        }

        CustomerOrder savedOrder = orderRepository.save(order);
        InvoiceCalculation totals = builder.build();

        invoiceRepository.save(new Invoice(
                savedOrder,
                invoiceNumber,
                customer.getEmail(),
                totals.subtotal(),
                totals.feesTotal(),
                totals.vatTotal(),
                totals.grandTotal()
        ));
    }

    private void addLine(CustomerOrder order, InvoiceBuilder builder, FixtureLine line) {
        Product product = line.product();
        BigDecimal unitPrice = product.getPrice();
        BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(line.quantity()));
        BigDecimal fee = productService.calculateExtraFee(product.getCategory(), subtotal)
                .setScale(InvoiceBuilder.MONEY_SCALE, InvoiceBuilder.ROUNDING);

        UUID vendorId = product.getVendor() == null ? null : product.getVendor().getId();

        order.addItem(new OrderItem(
                product.getId(),
                vendorId,
                product.getName(),
                product.getCategory(),
                line.quantity(),
                unitPrice,
                fee
        ));
        builder.addLine(subtotal, fee);
    }

    /**
     * Fixture contract with the scanner tests: {@code bbc} decodes to one box
     * of five units (two readings: 2 + 3), so the demo stock is increased by
     * five and the scan is recorded against the demo STAFF account.
     */
    private void seedSampleScan(AppUser staff, List<Product> products) {
        Product product = products.stream()
                .filter(candidate -> SAMPLE_SCAN_PRODUCT.equals(candidate.getName()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Demo scan product is missing: " + SAMPLE_SCAN_PRODUCT));

        if (scanRecordRepository.existsByProduct_IdAndInputAndUsername(
                product.getId(), SAMPLE_SCAN_SEQUENCE, staff.getEmail())) {
            return;
        }

        ScanRequest request = new ScanRequest();
        request.setProductId(product.getId());
        request.setSequence(SAMPLE_SCAN_SEQUENCE);

        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                staff.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_STAFF"))
        );

        scanService.processScan(request, SAMPLE_SCAN_SOURCE_IP, authentication);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private record FixtureProduct(
            String name,
            String description,
            Category category,
            String price,
            int stock,
            String size,
            Integer warrantyMonths,
            String material,
            Integer minAge
    ) {
    }

    private record FixtureLine(Product product, int quantity) {
    }
}

package com.redstack.bazaar.config;

import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.ScanRecord;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Fresh-database fixture counts, scan stock impact, and restart idempotence. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:demo-seeder;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
class DemoDataSeederTest {

    private static final String ADMIN_EMAIL = "admin@demo.test";
    private static final String ADMIN_PASSWORD = "admin-secret";
    private static final String STAFF_PASSWORD = "staff-secret";
    private static final String CUSTOMER_PASSWORD = "customer-secret";
    private static final String VENDOR_PASSWORD = "vendor-secret";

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
    private ScanRecordRepository scanRecordRepository;

    private DemoDataSeeder seeder() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        ProductService productService = new ProductService();
        // ScanService.processScan now adjusts stock through ProductService.adjustStock,
        // which only needs the product repository; the other @Autowired fields of
        // ProductService stay unused when seeding the demo scan.
        ReflectionTestUtils.setField(productService, "productRepository", productRepository);
        ScanService scanService = new ScanService(productRepository, scanRecordRepository, productService);

        return new DemoDataSeeder(
                appUserRepository,
                vendorProfileRepository,
                productRepository,
                orderRepository,
                invoiceRepository,
                scanRecordRepository,
                productService,
                scanService,
                encoder,
                ADMIN_EMAIL,
                ADMIN_PASSWORD,
                true,
                STAFF_PASSWORD,
                CUSTOMER_PASSWORD,
                VENDOR_PASSWORD
        );
    }

    @Test
    void seedsCompleteMarketplaceOnceAndKeepsCountsOnRestart() {
        DemoDataSeeder seeder = seeder();

        seeder.run(null);
        assertFixtureCounts();

        Long productCount = productRepository.count();
        Long orderCount = orderRepository.count();
        Long scanCount = scanRecordRepository.count();

        seeder.run(null);

        assertThat(productRepository.count()).isEqualTo(productCount);
        assertThat(orderRepository.count()).isEqualTo(orderCount);
        assertThat(scanRecordRepository.count()).isEqualTo(scanCount);
        assertFixtureCounts();
    }

    private void assertFixtureCounts() {
        assertThat(appUserRepository.count()).isEqualTo(6);

        AppUser staff = appUserRepository.findByEmail(DemoDataSeeder.STAFF_EMAIL)
                .orElseThrow();
        assertThat(staff.getRole()).isEqualTo(Role.STAFF);

        AppUser customer = appUserRepository.findByEmail(DemoDataSeeder.CUSTOMER_EMAIL)
                .orElseThrow();
        assertThat(customer.getRole()).isEqualTo(Role.CUSTOMER);

        assertThat(appUserRepository.findByEmail(ADMIN_EMAIL).orElseThrow().getRole())
                .isEqualTo(Role.ADMIN);

        VendorProfile approved = vendor(DemoDataSeeder.APPROVED_VENDOR_EMAIL);
        assertThat(approved.getStatus()).isEqualTo(VendorStatus.APPROVED);
        assertThat(vendor(DemoDataSeeder.PENDING_VENDOR_EMAIL).getStatus())
                .isEqualTo(VendorStatus.PENDING);
        assertThat(vendor(DemoDataSeeder.BLOCKED_VENDOR_EMAIL).getStatus())
                .isEqualTo(VendorStatus.BLOCKED);

        List<Product> products = productRepository.findAll();
        assertThat(products).hasSize(20);
        for (Category category : Category.values()) {
            assertThat(products.stream()
                    .filter(product -> product.getCategory() == category)
                    .count())
                    .isEqualTo(5);
        }

        assertThat(orderRepository.count()).isEqualTo(4);
        assertThat(orderRepository.findAll())
                .extracting(order -> order.getStatus())
                .containsExactlyInAnyOrder(
                        OrderStatus.PLACED,
                        OrderStatus.PAID,
                        OrderStatus.SHIPPED,
                        OrderStatus.DELIVERED
                );
        assertThat(invoiceRepository.count()).isEqualTo(4);

        Product scanned = productRepository
                .findByNameAndVendor_Id("Demo Wireless Earbuds", approved.getId())
                .orElseThrow();
        assertThat(scanned.getStock()).isEqualTo(40);

        List<ScanRecord> scans = scanRecordRepository.findAll();
        assertThat(scans).hasSize(1);
        ScanRecord scan = scans.get(0);
        assertThat(scan.getProduct().getId()).isEqualTo(scanned.getId());
        assertThat(scan.getOutput()).containsExactly(5);
        assertThat(scan.getUsername()).isEqualTo(staff.getEmail());
    }

    private VendorProfile vendor(String email) {
        UUID userId = appUserRepository.findByEmail(email).orElseThrow().getId();
        return vendorProfileRepository.findByUser_Id(userId).orElseThrow();
    }
}

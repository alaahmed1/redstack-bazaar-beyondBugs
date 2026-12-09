package com.redstack.bazaar;

import com.redstack.bazaar.dto.CategoryRevenueResponse;
import com.redstack.bazaar.dto.LowStockProductResponse;
import com.redstack.bazaar.dto.TopProductResponse;
import com.redstack.bazaar.dto.VendorRevenueResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.OrderItemRepository;
import com.redstack.bazaar.service.AdminReportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Report and vendor-view queries on an in-memory database. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:reports;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@Import(AdminReportService.class)
class AdminReportQueryTest {

    @Autowired
    private AdminReportService reports;
    @Autowired
    private OrderItemRepository orderItemRepository;
    @Autowired
    private TestEntityManager entities;

    private static UUID id(int n) {
        return new UUID(0, n);
    }

    private static OrderItem line(UUID productId, UUID vendorId, Category category,
                                  int quantity, String price, String fee) {
        return new OrderItem(productId, vendorId, "Product " + productId.getLeastSignificantBits(),
                category, quantity, new BigDecimal(price), new BigDecimal(fee));
    }

    private void order(OrderStatus status, OrderItem... items) {
        CustomerOrder order = new CustomerOrder("buyer@example.com");
        order.setStatus(status);
        for (OrderItem item : items) {
            order.addItem(item);
        }
        entities.persistAndFlush(order);
    }

    private VendorProfile vendor(String shop) {
        AppUser user = entities.persist(new AppUser(shop + "@example.com", "hash", Role.VENDOR));
        return entities.persistAndFlush(new VendorProfile(shop, user));
    }

    private static OrderItem units(int product, int quantity) {
        return line(id(product), null, Category.TOYS, quantity, "1.000", "0.000");
    }

    @Test
    void topFiveIsSortedByQuantityThenProductIdAndCountsOnlySales() {
        order(OrderStatus.PAID, units(1, 6), units(3, 8), units(4, 5));
        order(OrderStatus.SHIPPED, units(1, 4), units(2, 8), units(5, 3));
        order(OrderStatus.DELIVERED, units(6, 2), units(7, 1));
        order(OrderStatus.CANCELLED, units(7, 100));
        order(OrderStatus.PLACED, units(6, 100));
        order(OrderStatus.COMPLETED, units(5, 100));

        assertThat(reports.topProducts())
                .extracting(TopProductResponse::productId, TopProductResponse::quantitySold)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(id(1), 10L),
                        org.assertj.core.groups.Tuple.tuple(id(2), 8L),
                        org.assertj.core.groups.Tuple.tuple(id(3), 8L),
                        org.assertj.core.groups.Tuple.tuple(id(4), 5L),
                        org.assertj.core.groups.Tuple.tuple(id(5), 3L));
    }

    @Test
    void revenueIsGroupedByVendorAndCategoryWithoutCancelledOrUnpaidOrders() {
        VendorProfile a = vendor("alpha");
        VendorProfile b = vendor("beta");
        order(OrderStatus.PAID, line(id(1), a.getId(), Category.ELECTRONICS, 2, "10.000", "0.400"));
        order(OrderStatus.SHIPPED, line(id(2), a.getId(), Category.TOYS, 1, "3.500", "0.000"));
        order(OrderStatus.DELIVERED,
                line(id(3), b.getId(), Category.FURNITURE, 1, "20.000", "5.000"),
                line(id(4), null, Category.TOYS, 1, "1.000", "0.000"));
        order(OrderStatus.CANCELLED, line(id(1), a.getId(), Category.ELECTRONICS, 50, "10.000", "10.000"));
        order(OrderStatus.PLACED, line(id(3), b.getId(), Category.FURNITURE, 50, "20.000", "5.000"));

        assertThat(reports.revenueByVendor())
                .extracting(VendorRevenueResponse::vendorId, VendorRevenueResponse::shopName,
                        VendorRevenueResponse::quantitySold,
                        r -> r.itemsRevenue().toPlainString(),
                        r -> r.lineFees().toPlainString(),
                        r -> r.revenue().toPlainString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(b.getId(), "beta", 1L, "20.000", "5.000", "25.000"),
                        org.assertj.core.groups.Tuple.tuple(a.getId(), "alpha", 3L, "23.500", "0.400", "23.900"),
                        org.assertj.core.groups.Tuple.tuple(null, null, 1L, "1.000", "0.000", "1.000"));

        assertThat(reports.revenueByCategory())
                .extracting(CategoryRevenueResponse::category, CategoryRevenueResponse::quantitySold,
                        r -> r.revenue().toPlainString())
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(Category.FURNITURE, 1L, "25.000"),
                        org.assertj.core.groups.Tuple.tuple(Category.ELECTRONICS, 2L, "20.400"),
                        org.assertj.core.groups.Tuple.tuple(Category.TOYS, 2L, "4.500"));
    }

    @Test
    void lowStockListsOnlyProductsBelowFive() {
        for (int stock : new int[]{10, 5, 4, 0}) {
            Product product = new Product();
            product.setName("stock-" + stock);
            product.setStock(stock);
            product.setPrice(BigDecimal.ONE);
            product.setCategory(Category.TOYS);
            entities.persistAndFlush(product);
        }

        assertThat(reports.lowStock())
                .extracting(LowStockProductResponse::name, LowStockProductResponse::stock)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("stock-0", 0),
                        org.assertj.core.groups.Tuple.tuple("stock-4", 4));
    }

    @Test
    void reportsAreEmptyWhenThereIsNoData() {
        assertThat(reports.topProducts()).isEmpty();
        assertThat(reports.revenueByVendor()).isEmpty();
        assertThat(reports.revenueByCategory()).isEmpty();
        assertThat(reports.lowStock()).isEmpty();
    }

    @Test
    void vendorViewHasOnlyOwnLinesFromOrdersThatAreNotCancelled() {
        order(OrderStatus.PLACED, line(id(1), id(100), Category.TOYS, 1, "1.000", "0.000"));
        order(OrderStatus.PAID,
                line(id(2), id(100), Category.TOYS, 1, "1.000", "0.000"),
                line(id(3), id(200), Category.TOYS, 1, "1.000", "0.000"));
        order(OrderStatus.CANCELLED, line(id(4), id(100), Category.TOYS, 1, "1.000", "0.000"));

        assertThat(orderItemRepository.findByVendorIdAndOrder_StatusNotOrderByOrder_CreatedAtDesc(
                id(100), OrderStatus.CANCELLED))
                .extracting(OrderItem::getProductId)
                .containsExactlyInAnyOrder(id(1), id(2));
    }

    @Test
    void productPriceKeepsThreeDecimals() {
        Product product = new Product();
        product.setName("baisa");
        product.setPrice(new BigDecimal("1.255"));
        product.setCategory(Category.TOYS);
        UUID productId = entities.persistAndFlush(product).getId();
        entities.clear();

        assertThat(entities.find(Product.class, productId).getPrice().toPlainString())
                .isEqualTo("1.255");
    }
}

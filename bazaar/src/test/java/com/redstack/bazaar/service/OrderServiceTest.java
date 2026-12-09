package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.dto.VendorOrderLineResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;
import com.redstack.bazaar.repository.OrderItemRepository;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.throwable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Unit tests for transactional checkout (F8), rollback guards (F9) and the race path (F10). */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private CustomerOrderRepository orderRepository;
    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private AppUserRepository appUserRepository;
    @Mock
    private VendorProfileRepository vendorProfileRepository;
    @Mock
    private ProductService productService;
    @Mock
    private InvoiceService invoiceService;

    @InjectMocks
    private OrderService orderService;

    private Product product(UUID id, String name, String price, int stock, Category category) {
        Product p = new Product();
        p.setId(id);
        p.setName(name);
        p.setPrice(new BigDecimal(price));
        p.setStock(stock);
        p.setCategory(category);
        return p;
    }

    private Invoice stubInvoiceFor(CustomerOrder order) {
        return new Invoice(order, "INV-2026-000001", order.getCustomerEmail(),
                new BigDecimal("4.000"), new BigDecimal("0.080"),
                new BigDecimal("0.204"), new BigDecimal("4.284"));
    }

    @Test
    void checkoutReducesStockBuildsLineAndReturnsInvoiceSummary() {
        UUID id = UUID.randomUUID();
        Product p = product(id, "Laptop", "2.000", 10, Category.ELECTRONICS);

        when(productRepository.findById(id)).thenReturn(Optional.of(p));
        when(productService.calculateExtraFee(eq(Category.ELECTRONICS), any()))
                .thenReturn(new BigDecimal("0.080"));
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(i -> i.getArgument(0));
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(i -> i.getArgument(0));
        when(invoiceService.generateFor(any(CustomerOrder.class)))
                .thenAnswer(i -> stubInvoiceFor(i.getArgument(0)));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(id, 2)));
        OrderResponse response = orderService.checkout("buyer@example.com", request);

        assertThat(p.getStock()).isEqualTo(8);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(2);
        assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("2.000");
        assertThat(response.items().get(0).lineSubtotal()).isEqualByComparingTo("4.000");
        assertThat(response.items().get(0).lineFee()).isEqualByComparingTo("0.080");
        assertThat(response.invoiceNumber()).isEqualTo("INV-2026-000001");
        assertThat(response.grandTotal()).isEqualByComparingTo("4.284");

        verify(productRepository).saveAndFlush(p);
        verify(orderRepository).save(any(CustomerOrder.class));
    }

    @Test
    void checkoutWithInsufficientStockFailsAndTouchesNothing() {
        UUID id = UUID.randomUUID();
        Product p = product(id, "Chair", "5.000", 1, Category.FURNITURE);
        when(productRepository.findById(id)).thenReturn(Optional.of(p));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(id, 5)));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.CONFLICT);

        // F9: stock untouched, nothing persisted.
        assertThat(p.getStock()).isEqualTo(1);
        verify(productRepository, never()).saveAndFlush(any());
        verify(orderRepository, never()).save(any());
        verify(invoiceService, never()).generateFor(any());
    }

    @Test
    void checkoutWithUnknownProductReturns404() {
        UUID id = UUID.randomUUID();
        when(productRepository.findById(id)).thenReturn(Optional.empty());

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(id, 1)));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.NOT_FOUND);

        verify(orderRepository, never()).save(any());
    }

    @Test
    void lostOptimisticLockRaceIsReportedAsConflict() {
        UUID id = UUID.randomUUID();
        Product p = product(id, "Last unit", "9.000", 1, Category.TOYS);

        when(productRepository.findById(id)).thenReturn(Optional.of(p));
        when(productRepository.saveAndFlush(any(Product.class)))
                .thenThrow(new OptimisticLockingFailureException("version conflict"));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(id, 1)));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.CONFLICT);

        // F10: the losing checkout never saved an order or generated an invoice.
        verify(orderRepository, never()).save(any());
        verify(invoiceService, never()).generateFor(any());
    }

    @Test
    void duplicateProductLinesAreConsolidated() {
        UUID id = UUID.randomUUID();
        Product p = product(id, "Shirt", "3.000", 10, Category.CLOTHES);

        when(productRepository.findById(id)).thenReturn(Optional.of(p));
        when(productService.calculateExtraFee(eq(Category.CLOTHES), any()))
                .thenReturn(BigDecimal.ZERO);
        when(productRepository.saveAndFlush(any(Product.class))).thenAnswer(i -> i.getArgument(0));
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(i -> i.getArgument(0));
        when(invoiceService.generateFor(any(CustomerOrder.class)))
                .thenAnswer(i -> stubInvoiceFor(i.getArgument(0)));

        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(id, 1),
                new OrderItemRequest(id, 1)));

        OrderResponse response = orderService.checkout("buyer@example.com", request);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(2);
        assertThat(p.getStock()).isEqualTo(8);
    }

    @Test
    void combinedQuantityOverflowIsRejectedBeforeTouchingStock() {
        UUID id = UUID.randomUUID();
        // Two lines of the same product at Integer.MAX_VALUE each would overflow
        // an int sum to a negative number and bypass the stock check. The
        // long-based, range-checked consolidation rejects it up front.
        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(id, Integer.MAX_VALUE),
                new OrderItemRequest(id, Integer.MAX_VALUE)));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);

        // Rejected before any product lookup or save.
        verifyNoInteractions(productRepository);
        verify(orderRepository, never()).save(any());
        verify(invoiceService, never()).generateFor(any());
    }

    @Test
    void vendorSeesOnlyTheirOwnLines() {
        AppUser vendorUser = new AppUser("shop@example.com", "hash", Role.VENDOR);
        VendorProfile vendorProfile = new VendorProfile("Demo Shop", vendorUser);

        CustomerOrder order = new CustomerOrder("buyer@example.com");
        OrderItem line = new OrderItem(
                UUID.randomUUID(), UUID.randomUUID(), "Widget", Category.TOYS,
                3, new BigDecimal("2.000"), BigDecimal.ZERO);
        order.addItem(line); // wires item.getOrder() back-reference

        when(appUserRepository.findByEmail("shop@example.com"))
                .thenReturn(Optional.of(vendorUser));
        when(vendorProfileRepository.findByUser_Id(any()))
                .thenReturn(Optional.of(vendorProfile));
        when(orderItemRepository.findByVendorIdOrderByOrder_CreatedAtDesc(any()))
                .thenReturn(List.of(line));

        List<VendorOrderLineResponse> lines = orderService.getVendorLines("shop@example.com");

        assertThat(lines).hasSize(1);
        VendorOrderLineResponse dto = lines.get(0);
        assertThat(dto.productName()).isEqualTo("Widget");
        assertThat(dto.quantity()).isEqualTo(3);
        assertThat(dto.lineSubtotal()).isEqualByComparingTo("6.000");
        // The vendor DTO structurally carries no customer e-mail or invoice.
    }
}

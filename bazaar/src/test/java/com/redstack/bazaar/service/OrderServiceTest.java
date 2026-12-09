package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.dto.VendorOrderLineResponse;
import com.redstack.bazaar.entity.AppUser;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.entity.Role;
import com.redstack.bazaar.entity.VendorProfile;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.AppUserRepository;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;
import com.redstack.bazaar.repository.OrderItemRepository;
import com.redstack.bazaar.repository.VendorProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Unit tests for transactional checkout (F8), rollback guards (F9) and the race path (F10). */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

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

        when(productService.adjustStock(id, -2)).thenReturn(p);
        when(productService.calculateExtraFee(eq(Category.ELECTRONICS), any()))
                .thenReturn(new BigDecimal("0.080"));
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(i -> i.getArgument(0));
        when(invoiceService.generateFor(any(CustomerOrder.class)))
                .thenAnswer(i -> stubInvoiceFor(i.getArgument(0)));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(id, 2)));
        OrderResponse response = orderService.checkout("buyer@example.com", request);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(2);
        assertThat(response.items().get(0).unitPrice()).isEqualByComparingTo("2.000");
        assertThat(response.items().get(0).lineSubtotal()).isEqualByComparingTo("4.000");
        assertThat(response.items().get(0).lineFee()).isEqualByComparingTo("0.080");
        assertThat(response.invoiceNumber()).isEqualTo("INV-2026-000001");
        assertThat(response.grandTotal()).isEqualByComparingTo("4.284");

        verify(productService).adjustStock(id, -2);
        verify(orderRepository).save(any(CustomerOrder.class));
    }

    @Test
    void checkoutWithInsufficientStockFailsAndTouchesNothing() {
        UUID id = UUID.randomUUID();

        when(productService.adjustStock(eq(id), eq(-5)))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.CONFLICT, "Insufficient stock"));

        OrderRequest request = new OrderRequest(
                List.of(new OrderItemRequest(id, 5)));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.CONFLICT);

        verify(orderRepository, never()).save(any());
        verify(invoiceService, never()).generateFor(any());
    }

    @Test
    void checkoutWithUnknownProductReturns404() {
        UUID id = UUID.randomUUID();

        when(productService.adjustStock(id, -1))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found"));

        OrderRequest request = new OrderRequest(
                List.of(new OrderItemRequest(id, 1)));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.NOT_FOUND);

        verify(orderRepository, never()).save(any());
        verify(invoiceService, never()).generateFor(any());
    }

    @Test
    void lostOptimisticLockRaceIsReportedAsConflict() {
        UUID id = UUID.randomUUID();

        when(productService.adjustStock(id, -1))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.CONFLICT, "Stock changed concurrently"));

        OrderRequest request = new OrderRequest(
                List.of(new OrderItemRequest(id, 1)));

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

        when(productService.adjustStock(id, -2)).thenReturn(p);
        when(productService.calculateExtraFee(eq(Category.CLOTHES), any()))
                .thenReturn(BigDecimal.ZERO);
        when(orderRepository.save(any(CustomerOrder.class)))
                .thenAnswer(i -> i.getArgument(0));
        when(invoiceService.generateFor(any(CustomerOrder.class)))
                .thenAnswer(i -> stubInvoiceFor(i.getArgument(0)));

        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(id, 1),
                new OrderItemRequest(id, 1)));

        OrderResponse response = orderService.checkout("buyer@example.com", request);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).quantity()).isEqualTo(2);

        verify(productService).adjustStock(id, -2);
    }

    @Test
    void rejectsCombinedQuantityAboveLimit() {
        UUID id = UUID.randomUUID();

        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(id, 10000),
                new OrderItemRequest(id, 1)
        ));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(productService, never()).adjustStock(any(UUID.class), anyInt());
        verify(orderRepository, never()).save(any());
        verify(invoiceService, never()).generateFor(any());
    }

    @Test
    void rejectsLargeDuplicateQuantitiesWithoutAdjustingStock() {
        UUID id = UUID.randomUUID();

        OrderRequest request = new OrderRequest(List.of(
                new OrderItemRequest(id, Integer.MAX_VALUE),
                new OrderItemRequest(id, Integer.MAX_VALUE)
        ));

        assertThatThrownBy(() -> orderService.checkout("buyer@example.com", request))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(productService, never()).adjustStock(any(UUID.class), anyInt());
        verify(orderRepository, never()).save(any());
        verify(invoiceService, never()).generateFor(any());
    }

    @Test
    void lineFeeIsRoundedToOmrScaleSoInvoiceMatchesItsLines() {
        UUID id = UUID.randomUUID();
        Product p = product(id, "Cable", "0.025", 10, Category.ELECTRONICS);

        when(productService.adjustStock(id, -1)).thenReturn(p);
        when(productService.calculateExtraFee(eq(Category.ELECTRONICS), any()))
                .thenReturn(new BigDecimal("0.00050"));
        when(orderRepository.save(any(CustomerOrder.class))).thenAnswer(i -> i.getArgument(0));
        when(invoiceService.generateFor(any(CustomerOrder.class)))
                .thenAnswer(i -> stubInvoiceFor(i.getArgument(0)));

        OrderResponse response = orderService.checkout(
                "buyer@example.com", new OrderRequest(List.of(new OrderItemRequest(id, 1))));

        assertThat(response.items().get(0).lineFee()).isEqualTo(new BigDecimal("0.001"));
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
        // The vendor id comes from the signed-in user's profile; cancelled orders are excluded.
        when(orderItemRepository.findByVendorIdAndOrder_StatusNotOrderByOrder_CreatedAtDesc(
                vendorProfile.getId(), OrderStatus.CANCELLED))
                .thenReturn(List.of(line));

        List<VendorOrderLineResponse> lines = orderService.getVendorLines("shop@example.com");

        assertThat(lines).hasSize(1);
        VendorOrderLineResponse dto = lines.get(0);
        assertThat(dto.productName()).isEqualTo("Widget");
        assertThat(dto.quantity()).isEqualTo(3);
        assertThat(dto.lineSubtotal()).isEqualByComparingTo("6.000");
        assertThat(dto.orderStatus()).isEqualTo(OrderStatus.PLACED);
        // The vendor DTO structurally carries no customer e-mail or invoice.
    }
}

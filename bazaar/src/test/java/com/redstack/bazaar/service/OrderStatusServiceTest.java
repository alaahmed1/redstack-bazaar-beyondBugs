package com.redstack.bazaar.service;

import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.InstanceOfAssertFactories.throwable;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderStatusServiceTest {

    @Mock
    private CustomerOrderRepository orderRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private ProductService productService;

    @InjectMocks
    private OrderStatusService orderStatusService;

    private CustomerOrder createOrder(OrderStatus status) {
        CustomerOrder order = new CustomerOrder("buyer@example.com");
        order.setStatus(status);
        return order;
    }

    private Invoice createInvoice(CustomerOrder order) {
        return new Invoice(
                order,
                "INV-2026-000001",
                order.getCustomerEmail(),
                new BigDecimal("4.000"),
                new BigDecimal("0.080"),
                new BigDecimal("0.204"),
                new BigDecimal("4.284")
        );
    }

    private void stubOrder(UUID orderId, CustomerOrder order) {
        when(orderRepository.findByIdForUpdate(orderId))
                .thenReturn(Optional.of(order));

        when(orderRepository.save(order))
                .thenReturn(order);

        when(invoiceRepository.findByOrder_Id(orderId))
                .thenReturn(Optional.of(createInvoice(order)));
    }

    @Test
    void placedOrderCanBePaid() {
        UUID orderId = UUID.randomUUID();
        CustomerOrder order = createOrder(OrderStatus.PLACED);
        stubOrder(orderId, order);

        OrderResponse response =
                orderStatusService.updateStatus(orderId, OrderStatus.PAID);

        assertThat(response.status()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);

        verify(orderRepository).findByIdForUpdate(orderId);
        verify(orderRepository).save(order);
        verify(productService, never()).adjustStock(any(), anyInt());
    }

    @Test
    void paidOrderCanBeShipped() {
        UUID orderId = UUID.randomUUID();
        CustomerOrder order = createOrder(OrderStatus.PAID);
        stubOrder(orderId, order);

        OrderResponse response =
                orderStatusService.updateStatus(orderId, OrderStatus.SHIPPED);

        assertThat(response.status()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.SHIPPED);
        verify(orderRepository).save(order);
    }

    @Test
    void shippedOrderCanBeDelivered() {
        UUID orderId = UUID.randomUUID();
        CustomerOrder order = createOrder(OrderStatus.SHIPPED);
        stubOrder(orderId, order);

        OrderResponse response =
                orderStatusService.updateStatus(orderId, OrderStatus.DELIVERED);

        assertThat(response.status()).isEqualTo(OrderStatus.DELIVERED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.DELIVERED);
        verify(orderRepository).save(order);
    }

    @Test
    void placedOrderCanBeCancelledAndRestocksEveryItem() {
        UUID orderId = UUID.randomUUID();
        UUID firstProductId = UUID.randomUUID();
        UUID secondProductId = UUID.randomUUID();

        CustomerOrder order = createOrder(OrderStatus.PLACED);

        order.addItem(new OrderItem(
                firstProductId,
                null,
                "Shirt",
                Category.CLOTHES,
                2,
                new BigDecimal("2.000"),
                BigDecimal.ZERO
        ));

        order.addItem(new OrderItem(
                secondProductId,
                null,
                "Laptop",
                Category.ELECTRONICS,
                1,
                new BigDecimal("4.000"),
                BigDecimal.ZERO
        ));

        stubOrder(orderId, order);

        OrderResponse response =
                orderStatusService.updateStatus(orderId, OrderStatus.CANCELLED);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);

        verify(productService).adjustStock(firstProductId, 2);
        verify(productService).adjustStock(secondProductId, 1);
        verify(productService, times(2)).adjustStock(any(), anyInt());

        verify(orderRepository).save(order);
    }

    @Test
    void paidOrderCanBeCancelledAndRestocksItems() {
        UUID orderId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();

        CustomerOrder order = createOrder(OrderStatus.PAID);

        order.addItem(new OrderItem(
                productId,
                null,
                "Shoes",
                Category.CLOTHES,
                3,
                new BigDecimal("5.000"),
                BigDecimal.ZERO
        ));

        stubOrder(orderId, order);

        OrderResponse response =
                orderStatusService.updateStatus(orderId, OrderStatus.CANCELLED);

        assertThat(response.status()).isEqualTo(OrderStatus.CANCELLED);

        verify(productService).adjustStock(productId, 3);
        verify(orderRepository).save(order);
    }

    static Stream<Arguments> invalidTransitions() {
        return Stream.of(
                Arguments.of(OrderStatus.PLACED, OrderStatus.PLACED),
                Arguments.of(OrderStatus.PLACED, OrderStatus.SHIPPED),
                Arguments.of(OrderStatus.PLACED, OrderStatus.DELIVERED),
                Arguments.of(OrderStatus.PLACED, OrderStatus.COMPLETED),
                Arguments.of(OrderStatus.PAID, OrderStatus.PLACED),
                Arguments.of(OrderStatus.PAID, OrderStatus.DELIVERED),
                Arguments.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
                Arguments.of(OrderStatus.SHIPPED, OrderStatus.PAID),
                Arguments.of(OrderStatus.DELIVERED, OrderStatus.CANCELLED),
                Arguments.of(OrderStatus.CANCELLED, OrderStatus.PAID),
                Arguments.of(OrderStatus.COMPLETED, OrderStatus.DELIVERED)
        );
    }

    @ParameterizedTest
    @MethodSource("invalidTransitions")
    void invalidTransitionsReturn400(
            OrderStatus currentStatus,
            OrderStatus targetStatus) {

        UUID orderId = UUID.randomUUID();
        CustomerOrder order = createOrder(currentStatus);
        when(orderRepository.findByIdForUpdate(orderId))
                .thenReturn(Optional.of(order));

        assertThatThrownBy(() ->
                orderStatusService.updateStatus(orderId, targetStatus))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(order.getStatus()).isEqualTo(currentStatus);

        verify(orderRepository, never()).save(any());
        verify(productService, never()).adjustStock(any(), anyInt());
        verify(invoiceRepository, never()).findByOrder_Id(any());
    }

    @Test
    void nullTargetStatusReturns400() {
        UUID orderId = UUID.randomUUID();
        CustomerOrder order = createOrder(OrderStatus.PLACED);

        when(orderRepository.findByIdForUpdate(orderId))
                .thenReturn(Optional.of(order));

        assertThatThrownBy(() ->
                orderStatusService.updateStatus(orderId, null))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(orderRepository, never()).save(any());
        verify(productService, never()).adjustStock(any(), anyInt());
    }

    @Test
    void missingOrderReturns404() {
        UUID orderId = UUID.randomUUID();

        when(orderRepository.findByIdForUpdate(orderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                orderStatusService.updateStatus(orderId, OrderStatus.PAID))
                .asInstanceOf(throwable(ResponseStatusException.class))
                .extracting(ResponseStatusException::getStatusCode)
                .isEqualTo(HttpStatus.NOT_FOUND);

        verify(orderRepository).findByIdForUpdate(orderId);
        verify(orderRepository, never()).save(any());
        verify(productService, never()).adjustStock(any(), anyInt());
        verifyNoInteractions(invoiceRepository);
    }
}

package com.redstack.bazaar;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.dto.OrderResponse;
import com.redstack.bazaar.entity.OrderStatus;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.service.OrderService;
import com.redstack.bazaar.service.OrderStatusService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Real, committed transactions around cancellation: rollback of a failed
 * cancellation, two cancellations of one order, and cancellation racing a
 * checkout for the same product.
 */
@SpringBootTest
@TestPropertySource(properties = "bazaar.invoices.dir=target/cancel-race-invoices/${random.uuid}")
class OrderCancellationConcurrencyTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderStatusService orderStatusService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerOrderRepository orderRepository;
    @Autowired
    private PlatformTransactionManager txManager;

    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    @AfterEach
    void stopThreads() {
        pool.shutdownNow();
    }

    private Product createProduct(int stock) {
        Product product = new Product();
        product.setName("Cancel Race Item " + UUID.randomUUID());
        product.setPrice(new BigDecimal("2.000"));
        product.setStock(stock);
        product.setCategory(Category.CLOTHES);
        product.setSize("M");
        return productRepository.saveAndFlush(product);
    }

    private static String buyer() {
        return "cancel-" + UUID.randomUUID() + "@example.com";
    }

    private OrderResponse placeOrder(String buyer, OrderItemRequest... items) {
        return orderService.checkout(buyer, new OrderRequest(Arrays.asList(items)));
    }

    private int stockOf(UUID productId) {
        return productRepository.findById(productId).orElseThrow().getStock();
    }

    private OrderStatus statusOf(UUID orderId) {
        return orderRepository.findById(orderId).orElseThrow().getStatus();
    }

    @Test
    void failedCancellationRestoresNothing() {
        String buyer = buyer();
        List<UUID> ids = new ArrayList<>(List.of(createProduct(5).getId(), createProduct(5).getId()));
        ids.sort(null);
        OrderResponse order = placeOrder(buyer,
                new OrderItemRequest(ids.get(0), 2), new OrderItemRequest(ids.get(1), 2));
        // Stock is restored in id order, so the first line succeeds before the second fails.
        productRepository.deleteById(ids.get(1));

        assertThatThrownBy(() -> orderStatusService.cancelOwnOrder(order.orderId(), buyer))
                .isInstanceOf(ResponseStatusException.class);

        assertThat(stockOf(ids.get(0))).as("the first restore was rolled back").isEqualTo(3);
        assertThat(statusOf(order.orderId())).isEqualTo(OrderStatus.PLACED);
    }

    @Test
    void twoSimultaneousCancellationsRestoreStockOnce() throws Exception {
        String buyer = buyer();
        UUID productId = createProduct(5).getId();
        OrderResponse order = placeOrder(buyer, new OrderItemRequest(productId, 3));
        CountDownLatch firstHoldsLock = new CountDownLatch(1);

        Future<?> first = pool.submit(() -> new TransactionTemplate(txManager).executeWithoutResult(tx -> {
            orderStatusService.cancelOwnOrder(order.orderId(), buyer);
            firstHoldsLock.countDown();
            pause(); // keep the order row locked while the second request arrives
        }));
        Future<?> second = pool.submit(() -> {
            await(firstHoldsLock);
            orderStatusService.cancelOwnOrder(order.orderId(), buyer);
        });

        first.get(30, TimeUnit.SECONDS);
        assertThatThrownBy(() -> second.get(30, TimeUnit.SECONDS))
                .cause()
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(stockOf(productId)).isEqualTo(5);
        assertThat(statusOf(order.orderId())).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void checkoutHoldingStaleStockLosesToCancellation() throws Exception {
        String buyer = buyer();
        String rival = buyer();
        UUID productId = createProduct(5).getId();
        OrderResponse order = placeOrder(buyer, new OrderItemRequest(productId, 3));
        CountDownLatch stockRead = new CountDownLatch(1);
        CountDownLatch cancelled = new CountDownLatch(1);

        Future<?> checkout = pool.submit(() -> new TransactionTemplate(txManager).executeWithoutResult(tx -> {
            productRepository.findById(productId).orElseThrow();
            stockRead.countDown();
            await(cancelled);
            placeOrder(rival, new OrderItemRequest(productId, 2));
        }));
        await(stockRead);
        orderStatusService.cancelOwnOrder(order.orderId(), buyer);
        cancelled.countDown();

        assertConflict(checkout);
        assertThat(stockOf(productId)).isEqualTo(5);
        assertThat(orderRepository.findByCustomerEmailOrderByCreatedAtDesc(rival)).isEmpty();
    }

    @Test
    void cancellationHoldingStaleStockRollsBackAndSucceedsOnRetry() throws Exception {
        String buyer = buyer();
        UUID productId = createProduct(5).getId();
        OrderResponse order = placeOrder(buyer, new OrderItemRequest(productId, 3));
        CountDownLatch stockRead = new CountDownLatch(1);
        CountDownLatch sold = new CountDownLatch(1);

        Future<?> cancellation = pool.submit(() -> new TransactionTemplate(txManager).executeWithoutResult(tx -> {
            productRepository.findById(productId).orElseThrow();
            stockRead.countDown();
            await(sold);
            orderStatusService.cancelOwnOrder(order.orderId(), buyer);
        }));
        await(stockRead);
        placeOrder(buyer(), new OrderItemRequest(productId, 2));
        sold.countDown();

        assertConflict(cancellation);
        assertThat(stockOf(productId)).isZero();
        assertThat(statusOf(order.orderId())).isEqualTo(OrderStatus.PLACED);

        orderStatusService.cancelOwnOrder(order.orderId(), buyer);
        assertThat(stockOf(productId)).isEqualTo(3);
    }

    private static void assertConflict(Future<?> task) {
        assertThatThrownBy(() -> task.get(30, TimeUnit.SECONDS))
                .cause()
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the other transaction never arrived");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static void pause() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}

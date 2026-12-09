package com.redstack.bazaar;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end last-item race (F10): two customers try to buy the single unit in
 * stock at the same time. Optimistic locking (@Version on Product) plus the
 * checkout transaction must let exactly one succeed, leave stock at 0, and
 * create exactly one order.
 *
 * <p>Requires the Oracle dev database to be running (same as the application).</p>
 */
@SpringBootTest
@TestPropertySource(properties = "bazaar.invoices.dir=target/test-invoices")
class CheckoutConcurrencyTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerOrderRepository orderRepository;

    @Test
    void onlyOneCheckoutWinsTheLastUnit() throws Exception {
        // Unique customer e-mail per run so repeated runs don't interfere.
        String buyerA = "raceA-" + UUID.randomUUID() + "@example.com";
        String buyerB = "raceB-" + UUID.randomUUID() + "@example.com";

        Product product = new Product();
        product.setName("Last-Unit Item " + UUID.randomUUID());
        product.setPrice(new BigDecimal("12.500"));
        product.setStock(1);
        product.setCategory(Category.CLOTHES); // no extra fee, no validation at checkout
        product = productRepository.saveAndFlush(product);
        UUID productId = product.getId();

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(productId, 1)));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();

        Future<?> a = pool.submit(() -> attemptCheckout(startGate, request, buyerA, successes, failures));
        Future<?> b = pool.submit(() -> attemptCheckout(startGate, request, buyerB, successes, failures));

        startGate.countDown(); // release both at once
        a.get(20, TimeUnit.SECONDS);
        b.get(20, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertThat(successes.get()).as("exactly one checkout should win").isEqualTo(1);
        assertThat(failures.get()).as("the other should be rejected").isEqualTo(1);

        Product finalState = productRepository.findById(productId).orElseThrow();
        assertThat(finalState.getStock()).as("stock must not go negative").isEqualTo(0);

        long ordersA = orderRepository.findByCustomerEmailOrderByCreatedAtDesc(buyerA).size();
        long ordersB = orderRepository.findByCustomerEmailOrderByCreatedAtDesc(buyerB).size();
        assertThat(ordersA + ordersB).as("exactly one order persisted").isEqualTo(1);
    }

    private void attemptCheckout(CountDownLatch gate, OrderRequest request, String buyer,
                                 AtomicInteger successes, AtomicInteger failures) {
        try {
            gate.await();
            orderService.checkout(buyer, request);
            successes.incrementAndGet();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            // ResponseStatusException(409) or an optimistic-lock failure: the losing thread.
            failures.incrementAndGet();
        }
    }
}

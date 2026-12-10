package com.redstack.bazaar;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end last-item race (F10): two customers try to buy the single unit in
 * stock at the same time. Optimistic locking ({@code @Version} on Product) plus
 * the checkout transaction must let exactly one win, reject the other with a
 * 409, leave stock at 0, commit exactly one order and one invoice, and leave no
 * orphan invoice file from the rolled-back attempt.
 *
 * <p>Requires the Oracle dev database to be running (same as the application).</p>
 */
@SpringBootTest
@TestPropertySource(properties = "bazaar.invoices.dir=target/test-invoices")
class CheckoutConcurrencyTest {

    private static final Path INVOICE_DIR = Path.of("target/test-invoices");

    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerOrderRepository orderRepository;
    @Autowired
    private InvoiceRepository invoiceRepository;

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

        long invoicesBefore = invoiceRepository.count();
        Set<String> invoiceFilesBefore = listInvoiceFiles();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch startGate = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();
        AtomicInteger loserStatus = new AtomicInteger();

        Future<?> a = pool.submit(() -> attemptCheckout(startGate, request, buyerA, successes, failures, loserStatus));
        Future<?> b = pool.submit(() -> attemptCheckout(startGate, request, buyerB, successes, failures, loserStatus));

        startGate.countDown(); // release both at once
        a.get(20, TimeUnit.SECONDS);
        b.get(20, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertThat(successes.get()).as("exactly one checkout should win").isEqualTo(1);
        assertThat(failures.get()).as("the other should be rejected").isEqualTo(1);
        assertThat(loserStatus.get()).as("the losing checkout must be a 409 CONFLICT")
                .isEqualTo(HttpStatus.CONFLICT.value());

        Product finalState = productRepository.findById(productId).orElseThrow();
        assertThat(finalState.getStock()).as("stock must not go negative").isEqualTo(0);

        List<CustomerOrder> ordersA = orderRepository.findByCustomerEmailOrderByCreatedAtDesc(buyerA);
        List<CustomerOrder> ordersB = orderRepository.findByCustomerEmailOrderByCreatedAtDesc(buyerB);
        assertThat(ordersA.size() + ordersB.size()).as("exactly one order persisted").isEqualTo(1);

        // Exactly one invoice committed, belonging to the one committed order.
        CustomerOrder committedOrder = ordersA.isEmpty() ? ordersB.get(0) : ordersA.get(0);
        assertThat(invoiceRepository.count() - invoicesBefore)
                .as("exactly one invoice committed").isEqualTo(1);
        Invoice invoice = invoiceRepository.findByOrder_Id(committedOrder.getId())
                .orElseThrow(() -> new AssertionError("committed order has no invoice"));

        // No orphan invoice file: only the winner's file was created; the loser,
        // which rolled back before invoicing, left none behind.
        Set<String> newInvoiceFiles = listInvoiceFiles();
        newInvoiceFiles.removeAll(invoiceFilesBefore);
        assertThat(newInvoiceFiles)
                .as("only the winning checkout's invoice file exists, no orphan from the loser")
                .containsExactly(invoice.getInvoiceNumber() + ".txt");
    }

    private void attemptCheckout(CountDownLatch gate, OrderRequest request, String buyer,
                                 AtomicInteger successes, AtomicInteger failures,
                                 AtomicInteger loserStatus) {
        try {
            gate.await();
            orderService.checkout(buyer, request);
            successes.incrementAndGet();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ResponseStatusException e) {
            // The losing checkout: optimistic-lock loss mapped to 409 CONFLICT.
            failures.incrementAndGet();
            loserStatus.set(e.getStatusCode().value());
        } catch (RuntimeException e) {
            // Any other failure is unexpected; a sentinel makes the 409 assertion fail clearly.
            failures.incrementAndGet();
            loserStatus.set(-1);
        }
    }

    private Set<String> listInvoiceFiles() {
        if (!Files.isDirectory(INVOICE_DIR)) {
            return new HashSet<>();
        }
        try (Stream<Path> files = Files.list(INVOICE_DIR)) {
            return files.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .collect(Collectors.toCollection(HashSet::new));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not list invoice dir " + INVOICE_DIR, e);
        }
    }
}

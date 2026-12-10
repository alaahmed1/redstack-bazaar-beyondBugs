package com.redstack.bazaar;

import com.redstack.bazaar.dto.OrderItemRequest;
import com.redstack.bazaar.dto.OrderRequest;
import com.redstack.bazaar.entity.Product;
import com.redstack.bazaar.enums.Category;
import com.redstack.bazaar.repository.CustomerOrderRepository;
import com.redstack.bazaar.repository.InvoiceRepository;
import com.redstack.bazaar.repository.ProductRepository;
import com.redstack.bazaar.service.OrderService;
import com.redstack.bazaar.service.invoice.InvoiceFileWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Checkout atomicity on Oracle (F9): if invoice generation fails <em>after</em>
 * stock has been reduced and the order saved, the whole checkout transaction
 * must roll back — original stock intact, no order and no invoice committed.
 *
 * <p>The invoice file writer (the last, failure-prone step of generation) is
 * mocked to throw. The test is deliberately <strong>not</strong> {@code @Transactional},
 * so checkout's own transaction is the real boundary and the assertions read the
 * committed database in fresh transactions — a stale persistence context could
 * otherwise hide a missing rollback. Requires the Oracle dev database, like
 * {@link CheckoutConcurrencyTest}.</p>
 */
@SpringBootTest
@TestPropertySource(properties = "bazaar.invoices.dir=target/test-invoices")
class CheckoutRollbackIntegrationTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private CustomerOrderRepository orderRepository;
    @Autowired
    private InvoiceRepository invoiceRepository;

    /** Replace the real file writer so invoice generation fails at its last step. */
    @MockitoBean
    private InvoiceFileWriter fileWriter;

    private UUID productId;

    @AfterEach
    void cleanUp() {
        if (productId != null) {
            productRepository.deleteById(productId);
        }
    }

    @Test
    void invoiceFailureRollsBackStockOrderAndInvoice() {
        String buyer = "rollback-" + UUID.randomUUID() + "@example.com";
        int initialStock = 7;

        Product product = new Product();
        product.setName("Rollback Item " + UUID.randomUUID());
        product.setPrice(new BigDecimal("12.500"));
        product.setStock(initialStock);
        product.setCategory(Category.CLOTHES);
        productId = productRepository.saveAndFlush(product).getId();

        long invoicesBefore = invoiceRepository.count();

        // Invoice rendering (the last step of generateFor) blows up after stock
        // has already been decremented and the order + invoice row saved.
        when(fileWriter.write(any(), any()))
                .thenThrow(new RuntimeException("invoice rendering failed"));

        OrderRequest request = new OrderRequest(List.of(new OrderItemRequest(productId, 3)));

        assertThatThrownBy(() -> orderService.checkout(buyer, request))
                .isInstanceOf(RuntimeException.class);

        // Fresh reads against the committed database.
        assertThat(productRepository.findById(productId).orElseThrow().getStock())
                .as("stock must be restored by the rollback")
                .isEqualTo(initialStock);

        assertThat(orderRepository.findByCustomerEmailOrderByCreatedAtDesc(buyer))
                .as("no order should be committed")
                .isEmpty();

        assertThat(invoiceRepository.count())
                .as("no invoice should be committed")
                .isEqualTo(invoicesBefore);
    }
}

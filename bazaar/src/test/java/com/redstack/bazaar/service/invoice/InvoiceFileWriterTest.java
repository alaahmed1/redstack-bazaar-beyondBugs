package com.redstack.bazaar.service.invoice;

import com.redstack.bazaar.entity.CustomerOrder;
import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import com.redstack.bazaar.enums.Category;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Unit tests for rendering invoice files (F11). */
class InvoiceFileWriterTest {

    private Invoice sampleInvoice(CustomerOrder order) {
        order.addItem(new OrderItem(
                java.util.UUID.randomUUID(), java.util.UUID.randomUUID(), "Laptop", Category.ELECTRONICS,
                2, new BigDecimal("300.000"), new BigDecimal("12.000")));
        return new Invoice(order, "INV-2026-000001", "buyer@example.com",
                new BigDecimal("600.000"), new BigDecimal("12.000"),
                new BigDecimal("30.600"), new BigDecimal("642.600"));
    }

    @Test
    void writesReadableInvoiceFile(@TempDir Path dir) throws Exception {
        CustomerOrder order = new CustomerOrder("buyer@example.com");
        Invoice invoice = sampleInvoice(order);

        InvoiceFileWriter writer = new InvoiceFileWriter(dir);
        String path = writer.write(invoice, order.getItems());

        assertThat(Files.exists(Path.of(path))).isTrue();
        String content = Files.readString(Path.of(path));
        assertThat(content)
                .contains("INV-2026-000001")
                .contains("buyer@example.com")
                .contains("Laptop")
                .contains("GRAND TOTAL")
                .contains("642.600");
    }

    @Test
    void doesNotOverwriteAnExistingInvoiceFile(@TempDir Path dir) throws Exception {
        CustomerOrder order = new CustomerOrder("buyer@example.com");
        Invoice invoice = sampleInvoice(order);
        InvoiceFileWriter writer = new InvoiceFileWriter(dir);

        String path = writer.write(invoice, order.getItems());
        long sizeAfterFirst = Files.size(Path.of(path));

        // A second write for the same invoice number must fail, not overwrite.
        assertThatThrownBy(() -> writer.write(invoice, order.getItems()))
                .isInstanceOf(UncheckedIOException.class);
        assertThat(Files.size(Path.of(path))).isEqualTo(sizeAfterFirst);
    }

    @Test
    void failureLeavesNoOrphanFile(@TempDir Path dir) throws Exception {
        // Use an existing *file* as the base directory so createDirectories fails.
        Path notADir = dir.resolve("blocker");
        Files.writeString(notADir, "x");

        CustomerOrder order = new CustomerOrder("buyer@example.com");
        Invoice invoice = sampleInvoice(order);

        InvoiceFileWriter writer = new InvoiceFileWriter(notADir);

        assertThatThrownBy(() -> writer.write(invoice, order.getItems()))
                .isInstanceOf(UncheckedIOException.class);

        // The intended target file must not exist.
        assertThat(Files.exists(notADir.resolve("INV-2026-000001.txt"))).isFalse();
    }
}

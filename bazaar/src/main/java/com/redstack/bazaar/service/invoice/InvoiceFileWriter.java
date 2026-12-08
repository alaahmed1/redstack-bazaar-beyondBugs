package com.redstack.bazaar.service.invoice;

import com.redstack.bazaar.entity.Invoice;
import com.redstack.bazaar.entity.OrderItem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Renders an {@link Invoice} to a human-readable {@code .txt} file under a
 * configurable directory (default {@code invoices/}) and returns its path.
 *
 * <p>If writing fails midway, any partially written file is removed so no
 * orphan is left behind.</p>
 */
@Component
public class InvoiceFileWriter {

    private final Path baseDir;

    @Autowired
    public InvoiceFileWriter(@Value("${bazaar.invoices.dir:invoices}") String baseDir) {
        this.baseDir = Path.of(baseDir);
    }

    /** Test / explicit constructor. */
    public InvoiceFileWriter(Path baseDir) {
        this.baseDir = baseDir;
    }

    /**
     * Write the invoice file and return its absolute path as a string.
     *
     * @throws UncheckedIOException if the file cannot be written
     */
    public String write(Invoice invoice, List<OrderItem> lines) {
        Path target = baseDir.resolve(invoice.getInvoiceNumber() + ".txt");
        try {
            Files.createDirectories(baseDir);
            Files.writeString(target, render(invoice, lines), StandardCharsets.UTF_8);
            return target.toAbsolutePath().toString();
        } catch (IOException e) {
            // Don't leave a half-written invoice file behind.
            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // best effort cleanup
            }
            throw new UncheckedIOException(
                    "Failed to write invoice " + invoice.getInvoiceNumber(), e);
        }
    }

    private String render(Invoice invoice, List<OrderItem> lines) {
        DateTimeFormatter ts = DateTimeFormatter.ISO_INSTANT;
        StringBuilder sb = new StringBuilder();
        sb.append("========================================\n");
        sb.append("        RedStack Bazaar - INVOICE\n");
        sb.append("========================================\n");
        sb.append("Invoice #: ").append(invoice.getInvoiceNumber()).append('\n');
        sb.append("Customer : ").append(invoice.getCustomerEmail()).append('\n');
        sb.append("Issued   : ").append(ts.format(invoice.getIssuedAt())).append('\n');
        sb.append("Order    : ").append(invoice.getOrder().getId()).append('\n');
        sb.append("----------------------------------------\n");
        sb.append("Items:\n");
        for (OrderItem line : lines) {
            sb.append(String.format("  %-24s x%-3d @ %s = %s  (fee %s)%n",
                    truncate(line.getProductName()),
                    line.getQuantity(),
                    money(line.getUnitPrice()),
                    money(line.getLineSubtotal()),
                    money(line.getLineFee())));
        }
        sb.append("----------------------------------------\n");
        sb.append(String.format("  Subtotal   : %s OMR%n", money(invoice.getSubtotal())));
        sb.append(String.format("  Fees       : %s OMR%n", money(invoice.getFeesTotal())));
        sb.append(String.format("  VAT (%s%%)   : %s OMR%n",
                InvoiceBuilder.VAT_PERCENT, money(invoice.getVatTotal())));
        sb.append(String.format("  GRAND TOTAL: %s OMR%n", money(invoice.getGrandTotal())));
        sb.append("========================================\n");
        return sb.toString();
    }

    private String money(BigDecimal value) {
        return value.setScale(InvoiceBuilder.MONEY_SCALE, InvoiceBuilder.ROUNDING).toPlainString();
    }

    private String truncate(String name) {
        if (name == null) {
            return "";
        }
        return name.length() <= 24 ? name : name.substring(0, 21) + "...";
    }
}

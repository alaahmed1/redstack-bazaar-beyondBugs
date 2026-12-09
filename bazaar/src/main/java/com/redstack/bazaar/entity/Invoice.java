package com.redstack.bazaar.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * An immutable invoice generated for a completed order (F11).
 *
 * <p>Holds the money breakdown (subtotal, category fees, VAT, grand total),
 * a unique human-readable invoice number and the path of the rendered
 * invoice file.</p>
 */
@Entity
@Table(name = "INVOICE")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private CustomerOrder order;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 40)
    private String invoiceNumber;

    @Column(name = "customer_email", nullable = false, length = 254)
    private String customerEmail;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(nullable = false, precision = 19, scale = 3)
    private BigDecimal subtotal;

    @Column(name = "fees_total", nullable = false, precision = 19, scale = 3)
    private BigDecimal feesTotal;

    @Column(name = "vat_total", nullable = false, precision = 19, scale = 3)
    private BigDecimal vatTotal;

    @Column(name = "grand_total", nullable = false, precision = 19, scale = 3)
    private BigDecimal grandTotal;

    @Column(name = "file_path", length = 512)
    private String filePath;

    protected Invoice() {
        // Required by JPA.
    }

    public Invoice(CustomerOrder order, String invoiceNumber, String customerEmail,
                   BigDecimal subtotal, BigDecimal feesTotal, BigDecimal vatTotal,
                   BigDecimal grandTotal) {
        this.order = order;
        this.invoiceNumber = invoiceNumber;
        this.customerEmail = customerEmail;
        this.issuedAt = Instant.now();
        this.subtotal = subtotal;
        this.feesTotal = feesTotal;
        this.vatTotal = vatTotal;
        this.grandTotal = grandTotal;
    }

    public UUID getId() {
        return id;
    }

    public CustomerOrder getOrder() {
        return order;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getFeesTotal() {
        return feesTotal;
    }

    public BigDecimal getVatTotal() {
        return vatTotal;
    }

    public BigDecimal getGrandTotal() {
        return grandTotal;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }
}

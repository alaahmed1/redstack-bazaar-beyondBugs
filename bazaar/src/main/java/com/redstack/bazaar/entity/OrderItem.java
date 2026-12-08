package com.redstack.bazaar.entity;

import com.redstack.bazaar.enums.Category;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A single line in a {@link CustomerOrder}.
 *
 * <p>The product's name, category and price are <em>snapshotted</em> at
 * checkout time so the order and its invoice stay accurate even if the
 * product is later edited or deleted.</p>
 */
@Entity
@Table(name = "ORDER_ITEM")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    /** Reference to the purchased product (snapshot fields below guard against later edits). */
    @Column(name = "product_id", nullable = false)
    private UUID productId;

    /** Owning vendor at purchase time (nullable); used for the vendor-scoped view. */
    @Column(name = "vendor_id")
    private UUID vendorId;

    @Column(name = "product_name", nullable = false)
    private String productName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Category category;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 3)
    private BigDecimal unitPrice;

    @Column(name = "line_fee", nullable = false, precision = 19, scale = 3)
    private BigDecimal lineFee;

    protected OrderItem() {
        // Required by JPA.
    }

    public OrderItem(UUID productId, UUID vendorId, String productName, Category category,
                     int quantity, BigDecimal unitPrice, BigDecimal lineFee) {
        this.productId = productId;
        this.vendorId = vendorId;
        this.productName = productName;
        this.category = category;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineFee = lineFee;
    }

    /** Line subtotal before fees and VAT: unit price × quantity. */
    public BigDecimal getLineSubtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public UUID getId() {
        return id;
    }

    public CustomerOrder getOrder() {
        return order;
    }

    void setOrder(CustomerOrder order) {
        this.order = order;
    }

    public UUID getProductId() {
        return productId;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public String getProductName() {
        return productName;
    }

    public Category getCategory() {
        return category;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public BigDecimal getLineFee() {
        return lineFee;
    }
}

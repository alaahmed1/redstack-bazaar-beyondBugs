package com.redstack.bazaar.entity;

import com.redstack.bazaar.enums.OrderStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A customer order produced by checkout (F8).
 *
 * <p>The order and its {@link OrderItem} lines are persisted together in a
 * single transaction; if anything in the checkout fails, none of it is
 * written (F9 rollback).</p>
 */
@Entity
@Table(name = "CUSTOMER_ORDER")
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Customers are identified by their e-mail (see AppUser). */
    @Column(name = "customer_email", nullable = false, length = 254)
    private String customerEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected CustomerOrder() {
        // Required by JPA.
    }

    public CustomerOrder(String customerEmail) {
        this.customerEmail = customerEmail;
        this.createdAt = Instant.now();
        this.status = OrderStatus.COMPLETED;
    }

    /** Attach a line to this order and keep both sides of the relation in sync. */
    public void addItem(OrderItem item) {
        item.setOrder(this);
        this.items.add(item);
    }

    public UUID getId() {
        return id;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    public List<OrderItem> getItems() {
        return items;
    }
}

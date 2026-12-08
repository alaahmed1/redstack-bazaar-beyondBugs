package com.redstack.bazaar.entity;

/**
 * Shared lifecycle of a customer order.
 *
 * <p>Checkout (#4) creates orders at {@link #PLACED}. Staff transitions (#5)
 * then move an order {@code PLACED -> PAID -> SHIPPED -> DELIVERED}, and allow
 * {@link #CANCELLED} before shipping. This enum is the shared contract between
 * issues #4 and #5.</p>
 */
public enum OrderStatus {
    PLACED,
    PAID,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    COMPLETED
}

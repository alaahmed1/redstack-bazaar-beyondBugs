package com.redstack.bazaar.enums;

/**
 * Lifecycle of a customer order.
 * A checkout that succeeds lands on COMPLETED; CANCELLED is kept for
 * future flows (refunds / admin cancellation).
 */
public enum OrderStatus {
    COMPLETED,
    CANCELLED
}

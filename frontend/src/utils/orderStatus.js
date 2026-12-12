export const ORDER_STATUSES = ['PLACED', 'PAID', 'SHIPPED', 'DELIVERED', 'CANCELLED']

export const STATUS_LABELS = {
  PLACED: 'Placed',
  PAID: 'Paid',
  SHIPPED: 'Shipped',
  DELIVERED: 'Delivered',
  CANCELLED: 'Cancelled',
}

export const STATUS_COLORS = {
  PLACED: { bg: 'var(--status-warning-bg)', fg: 'var(--status-warning-fg)' },
  PAID: { bg: 'var(--status-neutral-bg)', fg: 'var(--status-neutral-fg)' },
  SHIPPED: { bg: 'var(--status-neutral-bg)', fg: 'var(--status-neutral-fg)' },
  DELIVERED: { bg: 'var(--status-success-bg)', fg: 'var(--status-success-fg)' },
  CANCELLED: { bg: 'var(--status-danger-bg)', fg: 'var(--status-danger-fg)' },
}

// Mirrors OrderStatusService: the only transitions the backend accepts.
export const NEXT_STATUSES = {
  PLACED: ['PAID', 'CANCELLED'],
  PAID: ['SHIPPED', 'CANCELLED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
}

// A customer may cancel their own order until it ships (same rule as the server).
export const canCustomerCancel = (status) => NEXT_STATUSES[status]?.includes('CANCELLED') ?? false

export const TIMELINE = ['PLACED', 'PAID', 'SHIPPED', 'DELIVERED']

import { Badge } from '@mantine/core'
import { STATUS_COLORS, STATUS_LABELS } from '../utils/orderStatus'
import { LOW_STOCK_THRESHOLD } from '../utils/categories'

export function StatusBadge({ status }) {
  const colors = STATUS_COLORS[status] ?? STATUS_COLORS.SHIPPED
  return (
    <Badge variant="filled" styles={{ root: { background: colors.bg, color: colors.fg, textTransform: 'none', fontWeight: 500, width: 'fit-content', maxWidth: 'none', overflow: 'visible' }, label: { overflow: 'visible', textOverflow: 'clip' } }}>
      {STATUS_LABELS[status] ?? status}
    </Badge>
  )
}

export function StockBadge({ stock }) {
  const state = stock <= 0
    ? { label: 'Sold out', bg: 'var(--status-danger-bg)', fg: 'var(--status-danger-fg)' }
    : stock < LOW_STOCK_THRESHOLD
      ? { label: 'Low stock', bg: 'var(--status-warning-bg)', fg: 'var(--status-warning-fg)' }
      : { label: 'In stock', bg: 'var(--status-success-bg)', fg: 'var(--status-success-fg)' }
  return (
    <Badge variant="filled" styles={{ root: { background: state.bg, color: state.fg, textTransform: 'none', fontWeight: 500 } }}>
      {state.label}
    </Badge>
  )
}

import { Text } from '@mantine/core'
import { TIMELINE, STATUS_LABELS } from '../../utils/orderStatus'

export function OrderTimeline({ status }) {
  if (status === 'CANCELLED') return <Text size="xs" c="dimmed">Order cancelled</Text>
  const reached = TIMELINE.indexOf(status)
  return (
    <ol aria-label="Order progress" style={{ display: 'flex', alignItems: 'center', gap: 6, listStyle: 'none', padding: 0, margin: 0, flexWrap: 'wrap' }}>
      {TIMELINE.map((step, i) => (
        <li key={step} style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: 12 }} aria-current={i === reached ? 'step' : undefined}>
          <span style={{ width: 8, height: 8, borderRadius: 8, background: i <= reached ? 'var(--brand-primary)' : 'var(--border-default)' }} />
          {STATUS_LABELS[step]}
          {i < TIMELINE.length - 1 && <span style={{ width: 18, height: 1, background: 'var(--border-default)' }} />}
        </li>
      ))}
    </ol>
  )
}

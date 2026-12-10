import { Group, Text } from '@mantine/core'
import { Money } from '../../components/Money'

const Row = ({ label, value, strong }) => (
  <Group justify="space-between" py={3} wrap="nowrap">
    <Text size="sm" c={strong ? undefined : 'dimmed'} fw={strong ? 500 : 400}>{label}</Text>
    <Money value={value} size={strong ? 18 : 14} strong={strong} />
  </Group>
)

export function OrderTotals({ totals }) {
  return (
    <div role="group" aria-label="Totals">
      <Row label="Order subtotal" value={totals.subtotal} />
      <Row label="Additional fees" value={totals.fees} />
      <Row label="VAT (5%)" value={totals.vat} />
      <div style={{ borderTop: '1px solid var(--border-default)', marginTop: 6, paddingTop: 6 }}>
        <Row label="Grand total" value={totals.total} strong />
      </div>
      <Text size="xs" c="dimmed" mt="xs">The server confirms the final amounts on your invoice.</Text>
    </div>
  )
}

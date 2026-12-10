import { Group, Text } from '@mantine/core'
import { Money } from '../../components/Money'
import { formatDate, shortId } from '../../utils/format'

const Row = ({ label, children, strong }) => (
  <Group justify="space-between" py={4} wrap="nowrap" align="baseline">
    <Text size="sm" c={strong ? undefined : 'dimmed'} fw={strong ? 500 : 400}>{label}</Text>
    <Text size="sm" fw={strong ? 500 : 400} component="div" ta="right">{children}</Text>
  </Group>
)

export function InvoiceCard({ invoice, cancelled = false }) {
  return (
    <section data-reveal className="bb-card" aria-label="Invoice">
      <Group justify="space-between" mb="sm">
        <span className="bb-display" style={{ fontSize: 18 }}>Beyond Bazaar</span>
        <Text fw={500}>Invoice</Text>
      </Group>
      {cancelled && <Text size="sm" c="red" mb="sm">Order cancelled. This invoice is kept as a record of the original order.</Text>}
      <div style={{ borderTop: '1px solid var(--border-default)', paddingTop: 8 }}>
        <Row label="Invoice no.">{invoice.invoiceNumber}</Row>
        <Row label="Date">{formatDate(invoice.issuedAt)}</Row>
        <Row label="Order">{shortId(invoice.orderId)}</Row>
        <Row label="Customer">{invoice.customerEmail}</Row>
      </div>
      <div style={{ borderTop: '1px solid var(--border-default)', marginTop: 8, paddingTop: 8 }}>
        {invoice.lines.map((l) => (
          <Row key={l.productId} label={`${l.productName} x ${l.quantity}`}>
            <Money value={l.lineSubtotal} size={14} />
          </Row>
        ))}
      </div>
      <div style={{ borderTop: '1px solid var(--border-default)', marginTop: 8, paddingTop: 8 }}>
        <Row label="Subtotal"><Money value={invoice.subtotal} size={14} /></Row>
        <Row label="Fees"><Money value={invoice.feesTotal} size={14} /></Row>
        <Row label="VAT"><Money value={invoice.vatTotal} size={14} /></Row>
      </div>
      <div style={{ borderTop: '1px solid var(--border-default)', marginTop: 8, paddingTop: 8 }}>
        <Row label="Total" strong><Money value={invoice.grandTotal} size={18} strong /></Row>
      </div>
    </section>
  )
}

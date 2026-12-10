import { Button, Group, Text } from '@mantine/core'
import { Link, useParams } from 'react-router-dom'
import { ErrorState, LoadingState } from '../components/States'
import { Money } from '../components/Money'
import { PageHeader } from '../components/PageHeader'
import { StatusBadge } from '../components/StatusBadge'
import { DownloadInvoiceButton } from '../features/invoices/DownloadInvoiceButton'
import { InvoiceCard } from '../features/invoices/InvoiceCard'
import { CancelOrder } from '../features/orders/CancelOrder'
import { OrderTimeline } from '../features/orders/OrderTimeline'
import { useOrder, useOrderInvoice } from '../features/orders/queries'
import { formatDate, shortId } from '../utils/format'

export function OrderDetailPage() {
  const { id } = useParams()
  const order = useOrder(id)
  const invoice = useOrderInvoice(id)

  if (order.isPending) return <LoadingState label="Loading order" />
  if (order.error) return <ErrorState error={order.error} onRetry={order.refetch} title="Could not load order" />
  const o = order.data

  return (
    <>
      <PageHeader eyebrow={formatDate(o.createdAt)} title={`Order ${shortId(o.orderId)}`}
        actions={[<Button key="b" component={Link} to="/orders" variant="default">All orders</Button>]} />
      <div className="bb-two-col" style={{ alignItems: 'start' }}>
        <div data-reveal className="bb-card">
          <Group justify="space-between" mb="sm"><StatusBadge status={o.status} /><OrderTimeline status={o.status} /></Group>
          {o.items.map((l) => (
            <Group key={l.productId} justify="space-between" py={10} style={{ borderTop: '1px solid var(--border-default)' }} wrap="nowrap">
              <div>
                <Text component={Link} to={`/products/${l.productId}`} fw={500} style={{ color: 'inherit' }}>{l.productName}</Text>
                <Text size="xs" c="dimmed">{l.quantity} x <Money value={l.unitPrice} size={12} /></Text>
              </div>
              <Money value={l.lineSubtotal} />
            </Group>
          ))}
          <Group justify="space-between" mt="md" pt="md" style={{ borderTop: '1px solid var(--border-default)' }}>
            <Text fw={500}>Total</Text><Money value={o.grandTotal} size={18} strong />
          </Group>
          {o.invoiceNumber && <div style={{ marginTop: 16 }}><DownloadInvoiceButton invoiceNumber={o.invoiceNumber} variant="default" /></div>}
          <CancelOrder key={o.orderId} order={o} />
        </div>
        {invoice.isPending ? <LoadingState label="Loading invoice" />
          : invoice.error ? <ErrorState error={invoice.error} onRetry={invoice.refetch} title="Invoice unavailable" />
          : <InvoiceCard invoice={invoice.data} cancelled={o.status === 'CANCELLED'} />}
      </div>
    </>
  )
}

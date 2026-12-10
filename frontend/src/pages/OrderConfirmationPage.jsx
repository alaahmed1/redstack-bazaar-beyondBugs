import { Badge, Button, Text } from '@mantine/core'
import { Link, useParams } from 'react-router-dom'
import { CheckoutSteps } from '../components/CheckoutSteps'
import { ErrorState, LoadingState } from '../components/States'
import { useAuth } from '../features/auth/useAuth'
import { DownloadInvoiceButton } from '../features/invoices/DownloadInvoiceButton'
import { InvoiceCard } from '../features/invoices/InvoiceCard'
import { useOrder, useOrderInvoice } from '../features/orders/queries'
import { nameFromEmail, shortId } from '../utils/format'

export function OrderConfirmationPage() {
  const { id } = useParams()
  const { user } = useAuth()
  const order = useOrder(id)
  const invoice = useOrderInvoice(id)

  if (order.isPending) return <LoadingState label="Loading your order" />
  if (order.error) return <ErrorState error={order.error} onRetry={order.refetch} />

  return (
    <>
    <CheckoutSteps current={3} />
    <div className="bb-two-col" style={{ alignItems: 'start' }}>
      <div data-reveal className="bb-card bb-on-tint" style={{ backgroundColor: 'var(--brand-accent)', minHeight: 300 }}>
        <Badge color="green" variant="light" mb="md">Order placed</Badge>
        <h1 className="bb-display" style={{ fontSize: 'var(--text-title)', margin: '0 0 16px' }}>
          Thank you, {nameFromEmail(user.email)}.
        </h1>
        <Text>Order {shortId(order.data.orderId)} is confirmed. Your stock is reserved and the invoice is ready.</Text>
        <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', marginTop: 20 }}>
          {order.data.invoiceNumber && <DownloadInvoiceButton invoiceNumber={order.data.invoiceNumber} />}
          <Button component={Link} to="/orders" variant="default">View my orders</Button>
        </div>
      </div>
      {invoice.isPending ? <LoadingState label="Loading invoice" />
        : invoice.error ? <ErrorState error={invoice.error} onRetry={invoice.refetch} title="Invoice unavailable" />
        : <InvoiceCard invoice={invoice.data} />}
    </div>
    </>
  )
}

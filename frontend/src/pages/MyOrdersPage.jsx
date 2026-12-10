import { useState } from 'react'
import { Button, Group, Text } from '@mantine/core'
import { Link } from 'react-router-dom'
import { EmptyState, ErrorState, LoadingState } from '../components/States'
import { Money } from '../components/Money'
import { PageHeader } from '../components/PageHeader'
import { StatusBadge } from '../components/StatusBadge'
import { FilterPills } from '../components/FilterPills'
import { OrderTimeline } from '../features/orders/OrderTimeline'
import { useMyOrders } from '../features/orders/queries'
import { formatDate, shortId } from '../utils/format'
import { ORDER_STATUSES, STATUS_LABELS } from '../utils/orderStatus'

export function MyOrdersPage() {
  const { data, isPending, error, refetch } = useMyOrders()
  const [filter, setFilter] = useState('ALL')

  if (isPending) return <LoadingState label="Loading your orders" />
  if (error) return <ErrorState error={error} onRetry={refetch} title="Could not load orders" />
  if (data.length === 0) return <EmptyState title="No orders yet" actionLabel="Browse catalog" actionTo="/catalog" />

  const sorted = [...data].sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
  const shown = filter === 'ALL' ? sorted : sorted.filter((o) => o.status === filter)
  const options = [{ value: 'ALL', label: 'All' }, ...ORDER_STATUSES.map((s) => ({ value: s, label: STATUS_LABELS[s] }))]

  return (
    <>
      <PageHeader eyebrow={`${data.length} orders`} title="My orders" />
      <FilterPills options={options} value={filter} onChange={setFilter} label="Filter orders by status" />
      {shown.length === 0 ? <EmptyState title="No orders with this status" /> : (
        <div style={{ display: 'grid', gap: 12, marginTop: 16 }}>
          {shown.map((o) => (
            <article key={o.orderId} data-reveal className="bb-card" style={{ padding: 20 }}>
              <Group justify="space-between" align="flex-start" wrap="wrap">
                <div style={{ minWidth: 0 }}>
                  <Group gap="sm" wrap="wrap">
                    <Text fw={500} size="lg">{shortId(o.orderId)}</Text>
                    <StatusBadge status={o.status} />
                  </Group>
                  <Text size="xs" c="dimmed">{formatDate(o.createdAt)} / {o.items.length} {o.items.length === 1 ? 'item' : 'items'}</Text>
                </div>
                <div className="bb-order-total">
                  <Money value={o.grandTotal} size={18} strong />
                  <div><Button component={Link} to={`/orders/${o.orderId}`} variant="default" size="xs" mt={8}>Details and invoice</Button></div>
                </div>
              </Group>
              <div style={{ marginTop: 12 }}><OrderTimeline status={o.status} /></div>
            </article>
          ))}
        </div>
      )}
    </>
  )
}

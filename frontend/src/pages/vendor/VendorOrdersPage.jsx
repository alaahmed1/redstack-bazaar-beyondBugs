import { useState } from 'react'
import { EmptyState, ErrorState, LoadingState } from '../../components/States'
import { FilterPills } from '../../components/FilterPills'
import { PageHeader } from '../../components/PageHeader'
import { useVendorLines } from '../../features/orders/queries'
import { VendorLinesTable } from '../../features/vendor/VendorLinesTable'
import { ORDER_STATUSES, STATUS_LABELS } from '../../utils/orderStatus'

export function VendorOrdersPage() {
  const { data, isPending, error, refetch } = useVendorLines()
  const [filter, setFilter] = useState('ALL')

  if (isPending) return <LoadingState label="Loading sales" />
  if (error) return <ErrorState error={error} onRetry={refetch} title="Could not load sales" />
  if (data.length === 0) return <EmptyState title="No sales yet" description="Lines sold from your products appear here. Buyer details are never shown to vendors." />

  const shown = filter === 'ALL' ? data : data.filter((l) => l.orderStatus === filter)
  const options = [{ value: 'ALL', label: `All ${data.length}` },
    ...ORDER_STATUSES.map((s) => ({ value: s, label: `${STATUS_LABELS[s]} ${data.filter((l) => l.orderStatus === s).length}` }))]

  return (
    <>
      <PageHeader eyebrow="vendor" title="Orders" />
      <FilterPills options={options} value={filter} onChange={setFilter} label="Filter sales by status" />
      <div data-reveal className="bb-card" style={{ marginTop: 16 }}>
        {shown.length === 0 ? <p>No sales with this status.</p> : <VendorLinesTable lines={shown} />}
      </div>
    </>
  )
}

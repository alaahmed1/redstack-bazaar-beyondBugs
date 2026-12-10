import { Group, Text } from '@mantine/core'
import { Link } from 'react-router-dom'
import { ErrorState, LoadingState } from '../../components/States'
import { Money } from '../../components/Money'
import { PageHeader } from '../../components/PageHeader'
import { SimpleBarChart } from '../../features/admin/charts'
import { useCategoryRevenue, useLowStock, useVendorRevenue } from '../../features/admin/queries'
import { CATEGORY_LABELS } from '../../utils/categories'

function Stat({ label, children, hint }) {
  return (
    <div data-reveal className="bb-card bb-glossy" style={{ padding: 20 }}>
      <Text size="sm" c="dimmed">{label}</Text>
      <div style={{ fontSize: 26, fontWeight: 500, marginTop: 4 }}>{children}</div>
      {hint && <Text size="xs" c="dimmed">{hint}</Text>}
    </div>
  )
}

export function AdminDashboardPage() {
  const vendors = useVendorRevenue()
  const categories = useCategoryRevenue()
  const lowStock = useLowStock()
  const failed = vendors.error ?? categories.error ?? lowStock.error
  const loading = vendors.isPending || categories.isPending || lowStock.isPending

  return (
    <>
      <PageHeader eyebrow="admin" title="Dashboard" />
      {failed ? <ErrorState error={failed} onRetry={() => { vendors.refetch(); categories.refetch(); lowStock.refetch() }} title="Could not load reports" />
        : loading ? <LoadingState label="Loading reports" /> : (
          <>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))', gap: 16, marginBottom: 20 }}>
              <Stat label="Revenue" hint="Items plus fees, excl. VAT"><Money value={vendors.data.reduce((s, v) => s + Number(v.revenue), 0)} size={26} strong /></Stat>
              <Stat label="Units sold">{categories.data.reduce((s, c) => s + Number(c.quantitySold), 0)}</Stat>
              <Stat label="Vendors with sales">{vendors.data.filter((v) => v.vendorId).length}</Stat>
              <Stat label="Low-stock products" hint="Fewer than 5 units">{lowStock.data.length}</Stat>
            </div>
            <div className="bb-two-col">
              <div data-reveal className="bb-card">
                <Text className="bb-heading" mb="sm">Revenue by category</Text>
                {categories.data.length === 0 ? <Text size="sm" c="dimmed">No sales yet.</Text>
                  : <SimpleBarChart money ariaLabel="Revenue by category" data={categories.data.map((c) => ({ label: CATEGORY_LABELS[c.category] ?? c.category, value: Number(c.revenue) }))} />}
              </div>
              <div data-reveal className="bb-card">
                <Group justify="space-between" mb="sm"><Text className="bb-heading">Low stock</Text><Link to="/admin/reports">All reports</Link></Group>
                {lowStock.data.length === 0 ? <Text size="sm" c="dimmed">No products are running low.</Text> : lowStock.data.slice(0, 6).map((p) => (
                  <Group key={p.productId} justify="space-between" py={8} style={{ borderTop: '1px solid var(--border-default)' }}>
                    <Text size="sm">{p.name}</Text><Text size="sm" fw={500}>{p.stock} left</Text>
                  </Group>
                ))}
              </div>
            </div>
          </>
        )}
    </>
  )
}

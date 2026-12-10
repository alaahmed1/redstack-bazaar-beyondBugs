import { useMemo } from 'react'
import { Button, Group, Text } from '@mantine/core'
import { IconAlertTriangle, IconBuildingStore, IconChartBar, IconPackage, IconPlus, IconReceipt2, IconTruckDelivery } from '@tabler/icons-react'
import { Link } from 'react-router-dom'
import { ErrorState, LoadingState } from '../../components/States'
import { Money } from '../../components/Money'
import { PageHeader } from '../../components/PageHeader'
import { StatusBadge } from '../../components/StatusBadge'
import { SimpleBarChart } from '../../features/admin/charts'
import { useAuth } from '../../features/auth/useAuth'
import { useVendorLines } from '../../features/orders/queries'
import { VendorLinesTable } from '../../features/vendor/VendorLinesTable'
import { VendorStat } from '../../features/vendor/VendorStat'
import { VendorStatusBanner } from '../../features/vendor/VendorStatusBanner'
import { summariseVendorLines } from '../../features/vendor/vendorStats'
import { LOW_STOCK_THRESHOLD } from '../../utils/categories'
import { nameFromEmail } from '../../utils/format'

const STATUS_ORDER = ['PLACED', 'PAID', 'SHIPPED', 'DELIVERED', 'CANCELLED']
const STATUS_LABEL = { APPROVED: 'Approved', PENDING: 'Awaiting approval', BLOCKED: 'Blocked' }

function Welcome({ user, canWrite }) {
  return (
    <section data-reveal className="bb-vwelcome" aria-label="Welcome">
      <div className="bb-vwelcome__copy">
        <p className="bb-mono">Welcome</p>
        <h2 className="bb-display" style={{ fontSize: 'var(--text-section)', margin: 0 }}>Welcome back, {nameFromEmail(user.email)}.</h2>
        <Group gap="xs" wrap="wrap">
          <IconBuildingStore size={18} aria-hidden="true" />
          <Text size="sm" style={{ overflowWrap: 'anywhere' }}>{user.email}</Text>
          <Text size="sm" fw={500}>/ {STATUS_LABEL[user.vendorStatus] ?? user.vendorStatus}</Text>
        </Group>
        <Group gap="sm" mt="xs">
          <Button component={Link} to="/vendor/products/new" className="bb-btn-yellow" leftSection={<IconPlus size={16} />} disabled={!canWrite}>New product</Button>
          <Button component={Link} to="/vendor/products" className="bb-btn-light" variant="default">Manage products</Button>
        </Group>
      </div>
      <div className="bb-vwelcome__photo">
        <img src="/assets/photos/vendor-store.webp" alt="Interior of a clothing store with shelves and hanging rails" width="960" height="540" decoding="async" />
        <span className="bb-vwelcome__caption bb-glass">Editorial image</span>
      </div>
    </section>
  )
}

export function VendorDashboardPage() {
  const { user } = useAuth()
  const { data, isPending, error, refetch } = useVendorLines()
  const stats = useMemo(() => (data ? summariseVendorLines(data) : null), [data])
  const canWrite = user.vendorStatus === 'APPROVED'

  return (
    <>
      <PageHeader eyebrow="vendor" title="Dashboard" />
      <Welcome user={user} canWrite={canWrite} />
      <div style={{ marginTop: 16 }}><VendorStatusBanner status={user.vendorStatus} /></div>
      {isPending ? <LoadingState label="Loading sales" />
        : error ? <ErrorState error={error} onRetry={refetch} title="Could not load sales" /> : (
          <>
            <div className="bb-statgrid">
              <VendorStat icon={IconReceipt2} label="Sold lines" tone="plum">{stats.lineCount}</VendorStat>
              <VendorStat icon={IconPackage} label="Units sold" tone="yellow">{stats.units}</VendorStat>
              <VendorStat icon={IconChartBar} label="Items sales" tone="plum"><Money value={stats.itemsSales} size={24} strong /></VendorStat>
              <VendorStat icon={IconTruckDelivery} label="Orders" tone="yellow">{stats.orderCount}</VendorStat>
            </div>

            <div className="bb-two-col" style={{ marginTop: 20, alignItems: 'start' }}>
              <section data-reveal className="bb-card" aria-label="Sales by category">
                <Text className="bb-heading" mb="sm">Items sales by category</Text>
                {stats.categorySales.length === 0
                  ? <Text size="sm" c="dimmed">No sales yet. Charts fill in once customers order your products.</Text>
                  : <SimpleBarChart money ariaLabel="Items sales by category" data={stats.categorySales} />}
              </section>
              <div style={{ display: 'grid', gap: 16 }}>
                <section data-reveal className="bb-card" aria-label="Orders by status">
                  <Text className="bb-heading" mb="xs">Orders by status</Text>
                  {stats.orderCount === 0 ? <Text size="sm" c="dimmed">No orders yet.</Text> : STATUS_ORDER.filter((s) => stats.byStatus[s]).map((s) => (
                    <Group key={s} justify="space-between" py={8} style={{ borderTop: '1px solid var(--border-default)' }}>
                      <StatusBadge status={s} /><Text fw={500}>{stats.byStatus[s]}</Text>
                    </Group>
                  ))}
                  <Button component={Link} to="/vendor/orders" variant="default" size="sm" mt="sm">View all orders</Button>
                </section>
                <section data-reveal className="bb-card" aria-label="Stock guidance">
                  <Group gap="xs" mb={4} wrap="nowrap"><IconAlertTriangle size={18} aria-hidden="true" /><Text className="bb-heading">Keep stock healthy</Text></Group>
                  <Text size="sm" c="dimmed">Products with fewer than {LOW_STOCK_THRESHOLD} units are flagged as low stock in admin reports. Stock is set when you create a product.</Text>
                </section>
              </div>
            </div>

            <section data-reveal className="bb-card" style={{ marginTop: 20 }} aria-label="Recent sales">
              <Text className="bb-heading" mb="xs">Recent sales</Text>
              {data.length === 0
                ? <Text size="sm" c="dimmed">No sales yet. Sold lines for your products appear here.</Text>
                : <VendorLinesTable lines={[...data].sort((a, b) => new Date(b.orderedAt) - new Date(a.orderedAt)).slice(0, 5)} />}
            </section>
          </>
        )}
    </>
  )
}

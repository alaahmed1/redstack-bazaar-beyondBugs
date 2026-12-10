import { Text } from '@mantine/core'
import { columnHelper } from '../../components/columnHelper'
import { DataTable } from '../../components/DataTable'
import { ErrorState, LoadingState } from '../../components/States'
import { Money } from '../../components/Money'
import { PageHeader } from '../../components/PageHeader'
import { SimpleBarChart } from '../../features/admin/charts'
import { useCategoryRevenue, useLowStock, useTopProducts, useVendorRevenue } from '../../features/admin/queries'
import { CATEGORY_LABELS } from '../../utils/categories'

const topColumns = columnHelper.columns([
  columnHelper.accessor('productName', { header: 'Product' }),
  columnHelper.accessor('quantitySold', { header: 'Units sold' }),
])
const vendorColumns = columnHelper.columns([
  columnHelper.accessor('shopName', { header: 'Vendor', cell: (c) => c.getValue() ?? 'No vendor' }),
  columnHelper.accessor('quantitySold', { header: 'Units' }),
  columnHelper.accessor('itemsRevenue', { header: 'Items', cell: (c) => <Money value={c.getValue()} /> }),
  columnHelper.accessor('lineFees', { header: 'Fees', cell: (c) => <Money value={c.getValue()} /> }),
  columnHelper.accessor('revenue', { header: 'Revenue', cell: (c) => <Money value={c.getValue()} strong /> }),
])
const categoryColumns = columnHelper.columns([
  columnHelper.accessor('category', { header: 'Category', cell: (c) => CATEGORY_LABELS[c.getValue()] ?? c.getValue() }),
  columnHelper.accessor('quantitySold', { header: 'Units' }),
  columnHelper.accessor('itemsRevenue', { header: 'Items', cell: (c) => <Money value={c.getValue()} /> }),
  columnHelper.accessor('lineFees', { header: 'Fees', cell: (c) => <Money value={c.getValue()} /> }),
  columnHelper.accessor('revenue', { header: 'Revenue', cell: (c) => <Money value={c.getValue()} strong /> }),
])
const lowColumns = columnHelper.columns([
  columnHelper.accessor('name', { header: 'Product' }),
  columnHelper.accessor('stock', { header: 'Stock left' }),
])

function Section({ title, query, children, empty }) {
  return (
    <section data-reveal className="bb-card" style={{ marginBottom: 20 }}>
      <Text className="bb-heading" mb="sm">{title}</Text>
      {query.isPending ? <LoadingState />
        : query.error ? <ErrorState error={query.error} onRetry={query.refetch} />
        : query.data.length === 0 ? <Text size="sm" c="dimmed">{empty}</Text>
        : children(query.data)}
    </section>
  )
}

export function AdminReportsPage() {
  const top = useTopProducts()
  const vendors = useVendorRevenue()
  const categories = useCategoryRevenue()
  const low = useLowStock()
  return (
    <>
      <PageHeader eyebrow="admin" title="Reports" />
      <Text className="bb-page-note" mb="md">Revenue is in OMR: items plus category fees, VAT excluded. Reports cover all orders; the API has no date filter.</Text>
      <Section title="Top products" query={top} empty="No sales yet.">
        {(rows) => (<>
          <SimpleBarChart ariaLabel="Units sold per top product" data={rows.map((r) => ({ label: r.productName, value: Number(r.quantitySold) }))} />
          <DataTable columns={topColumns} data={rows} caption="Top products" />
        </>)}
      </Section>
      <Section title="Revenue by vendor" query={vendors} empty="No vendor sales yet.">
        {(rows) => (<>
          <SimpleBarChart money ariaLabel="Revenue by vendor" data={rows.map((r) => ({ label: r.shopName ?? 'No vendor', value: Number(r.revenue) }))} />
          <DataTable columns={vendorColumns} data={rows} caption="Revenue by vendor" />
        </>)}
      </Section>
      <Section title="Revenue by category" query={categories} empty="No category sales yet.">
        {(rows) => (<>
          <SimpleBarChart money ariaLabel="Revenue by category" data={rows.map((r) => ({ label: CATEGORY_LABELS[r.category] ?? r.category, value: Number(r.revenue) }))} />
          <DataTable columns={categoryColumns} data={rows} caption="Revenue by category" />
        </>)}
      </Section>
      <Section title="Low stock (fewer than 5 units)" query={low} empty="No products are running low.">
        {(rows) => <DataTable columns={lowColumns} data={rows} caption="Low stock" />}
      </Section>
    </>
  )
}

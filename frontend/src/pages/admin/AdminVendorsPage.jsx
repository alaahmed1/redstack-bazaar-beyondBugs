import { Text } from '@mantine/core'
import { columnHelper } from '../../components/columnHelper'
import { DataTable } from '../../components/DataTable'
import { ErrorState, LoadingState, UnavailableState } from '../../components/States'
import { Money } from '../../components/Money'
import { PageHeader } from '../../components/PageHeader'
import { useVendorRevenue } from '../../features/admin/queries'

const columns = columnHelper.columns([
  columnHelper.accessor('shopName', { header: 'Vendor' }),
  columnHelper.accessor('vendorId', { header: 'Vendor ID', cell: (c) => <code style={{ fontSize: 12 }}>{c.getValue()}</code> }),
  columnHelper.accessor('quantitySold', { header: 'Units sold' }),
  columnHelper.accessor('revenue', { header: 'Revenue', cell: (c) => <Money value={c.getValue()} /> }),
])

export function AdminVendorsPage() {
  const vendors = useVendorRevenue()
  return (
    <>
      <PageHeader eyebrow="admin" title="Vendors" />
      <UnavailableState title="Vendor approval is not available">
        The backend on this branch has no endpoint to list vendors or to approve, reject or block them,
        so approval cannot be done from this app. New vendors stay Pending until that endpoint exists.
      </UnavailableState>
      <div data-reveal className="bb-card" style={{ marginTop: 16 }}>
        <Text className="bb-heading" mb="xs">Vendors with sales</Text>
        <Text size="sm" c="dimmed" mb="sm">Read-only, from the revenue report. Use a vendor ID when creating a product as admin.</Text>
        {vendors.isPending ? <LoadingState />
          : vendors.error ? <ErrorState error={vendors.error} onRetry={vendors.refetch} />
          : vendors.data.length === 0 ? <Text size="sm" c="dimmed">No vendor has sold anything yet.</Text>
          : <DataTable columns={columns} data={vendors.data} caption="Vendors with sales" />}
      </div>
    </>
  )
}

import { useMemo, useState } from 'react'
import { Alert, Button, Group, Text } from '@mantine/core'
import { useMutation } from '@tanstack/react-query'
import { adminApi } from '../../api/services'
import { columnHelper } from '../../components/columnHelper'
import { ConfirmModal } from '../../components/ConfirmModal'
import { DataTable } from '../../components/DataTable'
import { ErrorState, LoadingState, UnavailableState } from '../../components/States'
import { Money } from '../../components/Money'
import { PageHeader } from '../../components/PageHeader'
import { useVendorRevenue } from '../../features/admin/queries'

const STATUS_TEXT = { APPROVED: 'Approved', BLOCKED: 'Blocked' }

export function AdminVendorsPage() {
  const vendors = useVendorRevenue()
  // The report has no status field, so only changes made here are known.
  const [statuses, setStatuses] = useState({})
  const [toBlock, setToBlock] = useState(null)
  const [blockOpen, setBlockOpen] = useState(false)

  const change = useMutation({
    mutationFn: ({ vendorId, status }) => adminApi.setVendorStatus(vendorId, status),
    onSuccess: (vendor) => {
      setStatuses((current) => ({ ...current, [vendor.id]: vendor.status }))
      setBlockOpen(false)
    },
  })

  const { mutate, reset, isPending: isChanging } = change
  const columns = useMemo(() => columnHelper.columns([
    columnHelper.accessor('shopName', { header: 'Vendor' }),
    columnHelper.accessor('vendorId', { header: 'Vendor ID', cell: (c) => <code style={{ fontSize: 12 }}>{c.getValue()}</code> }),
    columnHelper.accessor('quantitySold', { header: 'Units sold' }),
    columnHelper.accessor('revenue', { header: 'Revenue', cell: (c) => <Money value={c.getValue()} /> }),
    columnHelper.display({
      id: 'status', header: 'Status',
      cell: ({ row }) => STATUS_TEXT[statuses[row.original.vendorId]] ?? 'Not reported',
    }),
    columnHelper.display({
      id: 'actions', header: '',
      cell: ({ row }) => {
        const { vendorId, shopName } = row.original
        return (
          <Group gap="xs" justify="flex-end" wrap="nowrap">
            <Button size="compact-sm" variant="default" disabled={isChanging || statuses[vendorId] === 'APPROVED'}
              aria-label={`Approve ${shopName}`} onClick={() => mutate({ vendorId, status: 'APPROVED' })}>Approve</Button>
            <Button size="compact-sm" variant="default" color="red" disabled={isChanging || statuses[vendorId] === 'BLOCKED'}
              aria-label={`Block ${shopName}`} onClick={() => { reset(); setToBlock({ vendorId, shopName }); setBlockOpen(true) }}>Block</Button>
          </Group>
        )
      },
    }),
  ]), [statuses, isChanging, mutate, reset])

  // Sales of products without a vendor are grouped under a null ID.
  const rows = useMemo(() => vendors.data?.filter((v) => v.vendorId) ?? [], [vendors.data])

  return (
    <>
      <PageHeader eyebrow="admin" title="Vendors" />
      <UnavailableState title="New vendors cannot be listed yet">
        The server has no endpoint that lists vendors or users, so pending applications and user
        roles cannot be managed here. Vendors that already have sales can be approved or blocked below.
      </UnavailableState>
      <div data-reveal className="bb-card" style={{ marginTop: 16 }}>
        <Text className="bb-heading" mb="xs">Vendors with sales</Text>
        <Text size="sm" c="dimmed" mb="sm">From the revenue report. Use a vendor ID when creating a product as admin.</Text>
        {change.isSuccess && <Alert color="green" radius="md" role="status" mb="sm">{change.data.shopName} is now {STATUS_TEXT[change.data.status].toLowerCase()}.</Alert>}
        {change.error && !blockOpen && <Alert color="red" radius="md" role="alert" mb="sm" title="Not changed">{change.error.message}</Alert>}
        {vendors.isPending ? <LoadingState />
          : vendors.error ? <ErrorState error={vendors.error} onRetry={vendors.refetch} />
          : rows.length === 0 ? <Text size="sm" c="dimmed">No vendor has sold anything yet.</Text>
          : <DataTable columns={columns} data={rows} caption="Vendors with sales" />}
      </div>
      <ConfirmModal opened={blockOpen} title="Block vendor" confirmLabel="Block"
        message={`Block "${toBlock?.shopName}"? They will not be able to add or change products.`}
        loading={isChanging} error={change.error?.message}
        onConfirm={() => mutate({ vendorId: toBlock.vendorId, status: 'BLOCKED' })} onClose={() => setBlockOpen(false)} />
    </>
  )
}

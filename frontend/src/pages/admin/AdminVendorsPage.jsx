import { useMemo, useState } from 'react'
import { Alert, Button, Group, SegmentedControl, Text } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { adminApi } from '../../api/services'
import { columnHelper } from '../../components/columnHelper'
import { ConfirmModal } from '../../components/ConfirmModal'
import { DataTable } from '../../components/DataTable'
import { ErrorState, LoadingState } from '../../components/States'
import { PageHeader } from '../../components/PageHeader'

const STATUS_TEXT = { PENDING: 'Pending', APPROVED: 'Approved', BLOCKED: 'Blocked' }
const FILTERS = [{ value: 'ALL', label: 'All' }, ...Object.entries(STATUS_TEXT).map(([value, label]) => ({ value, label }))]

export function AdminVendorsPage() {
  const queryClient = useQueryClient()
  const vendors = useQuery({ queryKey: ['admin', 'vendors'], queryFn: adminApi.vendors })
  const [filter, setFilter] = useState('ALL')
  const [toBlock, setToBlock] = useState(null)
  const [blockOpen, setBlockOpen] = useState(false)

  const change = useMutation({
    mutationFn: ({ vendorId, status }) => adminApi.setVendorStatus(vendorId, status),
    onSuccess: () => {
      setBlockOpen(false)
      queryClient.invalidateQueries({ queryKey: ['admin', 'vendors'] })
    },
  })

  const { mutate, reset, isPending: isChanging } = change
  const columns = useMemo(() => columnHelper.columns([
    columnHelper.accessor('shopName', { header: 'Vendor' }),
    columnHelper.accessor('email', { header: 'Email' }),
    columnHelper.accessor('id', { header: 'Vendor ID', cell: (c) => <code style={{ fontSize: 12 }}>{c.getValue()}</code> }),
    columnHelper.accessor('status', { header: 'Status', cell: (c) => STATUS_TEXT[c.getValue()] ?? c.getValue() }),
    columnHelper.display({
      id: 'actions', header: '',
      cell: ({ row }) => {
        const { id, shopName, status } = row.original
        // Rejecting an application and blocking a vendor set the same status.
        const refuse = status === 'PENDING' ? 'Reject' : 'Block'
        return (
          <Group gap="xs" justify="flex-end" wrap="nowrap">
            <Button size="compact-sm" variant="default" disabled={isChanging || status === 'APPROVED'}
              aria-label={`Approve ${shopName}`} onClick={() => mutate({ vendorId: id, status: 'APPROVED' })}>Approve</Button>
            <Button size="compact-sm" variant="default" color="red" disabled={isChanging || status === 'BLOCKED'}
              aria-label={`${refuse} ${shopName}`} onClick={() => { reset(); setToBlock({ vendorId: id, shopName, refuse }); setBlockOpen(true) }}>{refuse}</Button>
          </Group>
        )
      },
    }),
  ]), [isChanging, mutate, reset])

  const rows = useMemo(
    () => (vendors.data ?? []).filter((v) => filter === 'ALL' || v.status === filter),
    [vendors.data, filter],
  )

  return (
    <>
      <PageHeader eyebrow="admin" title="Vendors" />
      <div data-reveal className="bb-card">
        <Group justify="space-between" mb="sm">
          <Text size="sm" c="dimmed">Use a vendor ID when creating a product as admin.</Text>
          <SegmentedControl aria-label="Filter by status" data={FILTERS} value={filter} onChange={setFilter} />
        </Group>
        {change.isSuccess && <Alert color="green" radius="md" role="status" mb="sm">{change.data.shopName} is now {STATUS_TEXT[change.data.status].toLowerCase()}.</Alert>}
        {change.error && !blockOpen && <Alert color="red" radius="md" role="alert" mb="sm" title="Not changed">{change.error.message}</Alert>}
        {vendors.isPending ? <LoadingState label="Loading vendors" />
          : vendors.error ? <ErrorState error={vendors.error} onRetry={vendors.refetch} />
          : rows.length === 0 ? <Text size="sm" c="dimmed">No vendors to show.</Text>
          : <DataTable columns={columns} data={rows} caption="Vendors" />}
      </div>
      <ConfirmModal opened={blockOpen} title={`${toBlock?.refuse ?? 'Block'} vendor`} confirmLabel={toBlock?.refuse ?? 'Block'}
        message={`${toBlock?.refuse} "${toBlock?.shopName}"? They will not be able to add or change products.`}
        loading={isChanging} error={change.error?.message}
        onConfirm={() => mutate({ vendorId: toBlock.vendorId, status: 'BLOCKED' })} onClose={() => setBlockOpen(false)} />
    </>
  )
}

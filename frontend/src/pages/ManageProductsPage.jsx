import { useMemo, useState } from 'react'
import { Alert, Button, Group, Pagination, Text, TextInput } from '@mantine/core'
import { useDebouncedValue } from '@mantine/hooks'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconSearch } from '@tabler/icons-react'
import { Link } from 'react-router-dom'
import { productsApi } from '../api/services'
import { ConfirmModal } from '../components/ConfirmModal'
import { columnHelper } from '../components/columnHelper'
import { DataTable } from '../components/DataTable'
import { Money } from '../components/Money'
import { PageHeader } from '../components/PageHeader'
import { StockBadge } from '../components/StatusBadge'
import { EmptyState, ErrorState, LoadingState } from '../components/States'
import { useAuth } from '../features/auth/useAuth'
import { useProducts } from '../features/products/queries'
import { VendorStatusBanner } from '../features/vendor/VendorStatusBanner'
import { CATEGORY_LABELS } from '../utils/categories'

export function ManageProductsPage({ scope }) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(1)
  const [q] = useDebouncedValue(search.trim(), 350)
  const [toDelete, setToDelete] = useState(null)
  const [deleteOpen, setDeleteOpen] = useState(false)
  const [flash, setFlash] = useState(null)
  const { data, isPending, error, refetch } = useProducts({ page: page - 1, size: 10, ...(q && { q }), sort: 'name,asc' })
  const base = `/${scope}/products`
  const canWrite = scope === 'admin' || user.vendorStatus === 'APPROVED'

  const remove = useMutation({
    mutationFn: (id) => productsApi.remove(id),
    onSuccess: () => {
      setFlash(`Deleted "${toDelete.name}".`)
      setDeleteOpen(false)
      // Deleting the last row of the last page would leave an empty page behind.
      if (page > 1 && data?.content.length === 1) setPage(page - 1)
      queryClient.invalidateQueries({ queryKey: ['products'] })
    },
  })

  const resetRemove = remove.reset
  const columns = useMemo(() => columnHelper.columns([
    columnHelper.accessor('name', { header: 'Product' }),
    columnHelper.accessor('category', { header: 'Category', cell: (c) => CATEGORY_LABELS[c.getValue()] ?? c.getValue() }),
    columnHelper.accessor('price', { header: 'Price', cell: (c) => <Money value={c.getValue()} /> }),
    columnHelper.accessor('stock', { header: 'Stock', cell: (c) => <Group gap={8}><Text size="sm">{c.getValue()}</Text><StockBadge stock={c.getValue()} /></Group> }),
    columnHelper.display({
      id: 'actions', header: '',
      cell: ({ row }) => (
        <Group gap="xs" justify="flex-end" wrap="nowrap">
          <Button component={Link} to={`${base}/${row.original.id}/edit`} size="compact-sm" variant="default" disabled={!canWrite}>Edit</Button>
          <Button size="compact-sm" variant="default" color="red" disabled={!canWrite} onClick={() => { resetRemove(); setToDelete(row.original); setDeleteOpen(true) }}>Delete</Button>
        </Group>
      ),
    }),
  ]), [base, canWrite, resetRemove])

  return (
    <>
      <PageHeader eyebrow={scope} title="Products"
        actions={[
          <TextInput key="s" aria-label="Search products" placeholder="Search" radius="xl" leftSection={<IconSearch size={16} />}
            value={search} onChange={(e) => { setSearch(e.currentTarget.value); setPage(1) }} />,
          <Button key="n" component={Link} to={`${base}/new`} disabled={!canWrite}>New product</Button>,
        ]} />
      {scope === 'vendor' && <VendorStatusBanner status={user.vendorStatus} />}
      <Text className="bb-page-note" mb="sm">
        The API cannot list products by vendor, so this shows the whole catalog.
        The server rejects edits and deletes of products you do not own.
      </Text>
      {flash && <Alert color="green" radius="lg" role="status" mb="sm">{flash}</Alert>}
      <div data-reveal className="bb-card">
        {isPending ? <LoadingState label="Loading products" />
          : error ? <ErrorState error={error} onRetry={refetch} />
          : data.content.length === 0 ? <EmptyState title="No products found" />
          : <DataTable columns={columns} data={data.content} caption="Products" />}
        {data?.totalPages > 1 && <Group justify="center" mt="md"><Pagination total={data.totalPages} value={page} onChange={setPage} color="bb" getControlProps={(control) => ({ 'aria-label': `${control} page` })} /></Group>}
      </div>
      <ConfirmModal opened={deleteOpen} title="Delete product" confirmLabel="Delete"
        message={`Delete "${toDelete?.name}"? This cannot be undone.`}
        loading={remove.isPending} error={remove.error?.message}
        onConfirm={() => remove.mutate(toDelete.id)} onClose={() => setDeleteOpen(false)} />
    </>
  )
}

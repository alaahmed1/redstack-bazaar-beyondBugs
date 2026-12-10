import { useMemo, useState } from 'react'
import { Alert, Button, Group, Text } from '@mantine/core'
import { useMutation, useQueries, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { productsApi } from '../../api/services'
import { columnHelper } from '../../components/columnHelper'
import { ConfirmModal } from '../../components/ConfirmModal'
import { DataTable } from '../../components/DataTable'
import { Money } from '../../components/Money'
import { PageHeader } from '../../components/PageHeader'
import { EmptyState, ErrorState, LoadingState, UnavailableState } from '../../components/States'
import { StockBadge } from '../../components/StatusBadge'
import { useAuth } from '../../features/auth/useAuth'
import { useVendorLines } from '../../features/orders/queries'
import { createdProductIds } from '../../features/vendor/createdProducts'
import { VendorStatusBanner } from '../../features/vendor/VendorStatusBanner'
import { CATEGORY_LABELS } from '../../utils/categories'

// Products this vendor is known to own: the server returns sold lines for the vendor's
// own products only, plus anything created in this tab.
function useOwnProducts(userId) {
  const sales = useVendorLines()
  const ids = useMemo(
    () => [...new Set([...createdProductIds(userId), ...(sales.data ?? []).map((l) => l.productId)])],
    [userId, sales.data],
  )
  const results = useQueries({
    queries: ids.map((id) => ({ queryKey: ['product', id], queryFn: () => productsApi.get(id) })),
  })
  // A 404 means the product has since been deleted.
  const failed = results.find((r) => r.error && r.error.status !== 404)
  return {
    products: results.filter((r) => r.data && r.error?.status !== 404).map((r) => r.data),
    isPending: sales.isPending || results.some((r) => r.isPending),
    error: sales.error ?? failed?.error,
    refetch: () => { sales.refetch(); results.forEach((r) => r.refetch()) },
  }
}

export function VendorProductsPage() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const { products, isPending, error, refetch } = useOwnProducts(user.id)
  const [toDelete, setToDelete] = useState(null)
  const [deleteOpen, setDeleteOpen] = useState(false)
  const [flash, setFlash] = useState(null)
  const canWrite = user.vendorStatus === 'APPROVED'

  const remove = useMutation({
    mutationFn: (id) => productsApi.remove(id),
    onSuccess: () => {
      setFlash(`Deleted "${toDelete.name}".`)
      setDeleteOpen(false)
      queryClient.invalidateQueries({ queryKey: ['products'] })
      queryClient.invalidateQueries({ queryKey: ['product'] })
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
          <Button component={Link} to={`/vendor/products/${row.original.id}/edit`} size="compact-sm" variant="default" disabled={!canWrite}>Edit</Button>
          <Button size="compact-sm" variant="default" color="red" disabled={!canWrite} onClick={() => { resetRemove(); setToDelete(row.original); setDeleteOpen(true) }}>Delete</Button>
        </Group>
      ),
    }),
  ]), [canWrite, resetRemove])

  return (
    <>
      <PageHeader eyebrow="vendor" title="Products"
        actions={[<Button key="n" component={Link} to="/vendor/products/new" disabled={!canWrite}>New product</Button>]} />
      <VendorStatusBanner status={user.vendorStatus} />
      <UnavailableState title="This is not your full product list">
        The server cannot yet list products by vendor. Shown here: products of yours that have sales,
        and products you created since opening this tab.
      </UnavailableState>
      {flash && <Alert color="green" radius="lg" role="status" mt="sm">{flash}</Alert>}
      <div data-reveal className="bb-card" style={{ marginTop: 16 }}>
        {error ? <ErrorState error={error} onRetry={refetch} title="Could not load your products" />
          : isPending ? <LoadingState label="Loading your products" />
          : products.length === 0 ? <EmptyState title="Nothing to show yet" description="Products appear here after you create them or after their first sale." />
          : <DataTable columns={columns} data={products} caption="Your products" />}
      </div>
      <ConfirmModal opened={deleteOpen} title="Delete product" confirmLabel="Delete"
        message={`Delete "${toDelete?.name}"? This cannot be undone.`}
        loading={remove.isPending} error={remove.error?.message}
        onConfirm={() => remove.mutate(toDelete.id)} onClose={() => setDeleteOpen(false)} />
    </>
  )
}

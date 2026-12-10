import { useState } from 'react'
import { Alert, Button } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { ordersApi } from '../../api/services'
import { ConfirmModal } from '../../components/ConfirmModal'
import { useAuth } from '../auth/useAuth'
import { shortId } from '../../utils/format'
import { canCustomerCancel } from '../../utils/orderStatus'

// A cancellation changes the order, the lists it appears in, product stock and reports.
const AFFECTED_QUERIES = ['orders', 'order', 'products', 'product', 'reports']

export function CancelOrder({ order }) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [isConfirming, setConfirming] = useState(false)

  const refresh = () => {
    for (const key of AFFECTED_QUERIES) queryClient.invalidateQueries({ queryKey: [key] })
  }

  const cancel = useMutation({
    mutationFn: () => ordersApi.cancel(order.orderId),
    onSuccess: (cancelled) => {
      queryClient.setQueryData(['order', order.orderId], cancelled)
      setConfirming(false)
      refresh()
    },
    // The order may have shipped or been cancelled elsewhere: show its real status.
    onError: refresh,
  })

  const canCancel = user?.role === 'CUSTOMER' && canCustomerCancel(order.status)
  const count = order.items.length

  const open = () => { cancel.reset(); setConfirming(true) }

  return (
    <div style={{ marginTop: 16 }}>
      {cancel.isSuccess && (
        <Alert color="green" radius="md" role="status">Your order was cancelled and its items were returned to stock.</Alert>
      )}
      {cancel.error && !isConfirming && (
        <Alert color="red" radius="md" role="alert" title="Order not cancelled">{cancel.error.message}</Alert>
      )}
      {canCancel && <Button variant="outline" color="red" onClick={open}>Cancel Order</Button>}
      <ConfirmModal opened={isConfirming} title="Cancel this order?" confirmLabel="Cancel entire order" dismissLabel="Keep order"
        message={`This cancels the entire order ${shortId(order.orderId)} (${count} ${count === 1 ? 'item' : 'items'}). Single items cannot be cancelled. Your invoice stays available. This cannot be undone.`}
        loading={cancel.isPending} error={cancel.error?.message}
        onConfirm={() => cancel.mutate()}
        onClose={() => { if (!cancel.isPending) setConfirming(false) }} />
    </div>
  )
}

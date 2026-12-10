import { useState } from 'react'
import { Alert, Button, Group, Select, Stack, Text, TextInput } from '@mantine/core'
import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Controller, useForm } from 'react-hook-form'
import { z } from 'zod'
import { ordersApi } from '../api/services'
import { columnHelper } from '../components/columnHelper'
import { ConfirmModal } from '../components/ConfirmModal'
import { DataTable } from '../components/DataTable'
import { Money } from '../components/Money'
import { PageHeader } from '../components/PageHeader'
import { StatusBadge } from '../components/StatusBadge'
import { UnavailableState } from '../components/States'
import { useAuth } from '../features/auth/useAuth'
import { formatDate, shortId } from '../utils/format'
import { NEXT_STATUSES, ORDER_STATUSES, STATUS_LABELS } from '../utils/orderStatus'

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i
const schema = z.object({
  orderId: z.string().trim().regex(UUID, 'Enter the full order ID (UUID)'),
  status: z.enum(ORDER_STATUSES, { error: 'Choose a status' }),
})

const columns = columnHelper.columns([
  columnHelper.accessor('orderId', { header: 'Order', cell: (c) => <code title={c.getValue()}>{shortId(c.getValue())}</code> }),
  columnHelper.accessor('customerEmail', { header: 'Customer' }),
  columnHelper.accessor('createdAt', { header: 'Date', cell: (c) => formatDate(c.getValue()) }),
  columnHelper.accessor('grandTotal', { header: 'Total', cell: (c) => <Money value={c.getValue()} /> }),
  columnHelper.accessor('status', { header: 'Status', cell: (c) => <StatusBadge status={c.getValue()} /> }),
])

export function StaffOrdersPage() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const [updated, setUpdated] = useState([])
  const [current, setCurrent] = useState(null)
  const [lookupError, setLookupError] = useState(null)
  const [isLookingUp, setLookingUp] = useState(false)
  const [pendingCancel, setPendingCancel] = useState(null)
  const { register, control, handleSubmit, getValues, setValue, formState: { errors } } = useForm({
    resolver: zodResolver(schema), defaultValues: { orderId: '', status: null },
  })

  const lookup = async () => {
    const orderId = getValues('orderId').trim()
    setLookupError(null)
    setCurrent(null)
    if (!UUID.test(orderId)) { setLookupError('Enter the full order ID (UUID) first.'); return }
    setLookingUp(true)
    try {
      const order = await ordersApi.get(orderId)
      setCurrent(order)
      setValue('status', NEXT_STATUSES[order.status][0] ?? null)
    } catch (e) {
      setLookupError(e.message)
    } finally {
      setLookingUp(false)
    }
  }

  const update = useMutation({
    mutationFn: ({ orderId, status }) => ordersApi.updateStatus(orderId, status),
    onSuccess: (order) => {
      setUpdated((list) => [order, ...list.filter((o) => o.orderId !== order.orderId)])
      setCurrent(order)
      setPendingCancel(null)
      // The status just sent is no longer a valid next step.
      setValue('status', null)
      // A status change moves report figures, and a cancellation returns stock.
      for (const key of ['orders', 'order', 'reports', 'products', 'product']) {
        queryClient.invalidateQueries({ queryKey: [key] })
      }
    },
  })

  // Cancelling cannot be undone, so it asks first.
  const submit = (values) => {
    if (values.status !== 'CANCELLED') { update.mutate(values); return }
    update.reset()
    setPendingCancel(values)
  }

  const allowed = current ? NEXT_STATUSES[current.status] : ORDER_STATUSES
  return (
    <>
      <PageHeader eyebrow={user.role.toLowerCase()} title="Orders" />
      <UnavailableState title="No order list endpoint">
        The API cannot list orders for staff or admins, so enter an order ID to update its status.
        Only these changes are accepted: Placed to Paid or Cancelled, Paid to Shipped or Cancelled, Shipped to Delivered.
      </UnavailableState>
      <form data-reveal className="bb-card" style={{ maxWidth: 640, margin: '16px 0' }} onSubmit={handleSubmit(submit)} noValidate>
        <Stack gap="sm">
          <TextInput label="Order ID" placeholder="00000000-0000-0000-0000-000000000000" error={errors.orderId?.message ?? lookupError}
            {...register('orderId', {
              // A different ID must not inherit the previous order's allowed statuses.
              onChange: () => { setCurrent(null); setLookupError(null); update.reset() },
            })} />
          {user.role === 'ADMIN' && <Group><Button variant="default" size="xs" loading={isLookingUp} onClick={lookup}>Look up order</Button></Group>}
          {current && <Group gap="xs"><Text size="sm">Current status:</Text><StatusBadge status={current.status} /></Group>}
          <Controller name="status" control={control} render={({ field }) => (
            <Select label="New status" allowDeselect={false} value={field.value} onChange={field.onChange} error={errors.status?.message}
              data={allowed.map((s) => ({ value: s, label: STATUS_LABELS[s] }))} placeholder={allowed.length ? 'Choose' : 'No further changes possible'} />
          )} />
          {update.error && <Alert color="red" radius="md" role="alert" title="Not updated">{update.error.message}</Alert>}
          {update.isSuccess && <Alert color="green" radius="md" role="status">Order {shortId(update.data.orderId)} is now {STATUS_LABELS[update.data.status]}.</Alert>}
          <Button type="submit" loading={update.isPending} disabled={allowed.length === 0}>Update status</Button>
        </Stack>
      </form>
      {updated.length > 0 && (
        <div data-reveal className="bb-card">
          <Text className="bb-heading" mb="xs">Updated this session</Text>
          <DataTable columns={columns} data={updated} caption="Updated orders" />
        </div>
      )}
      <ConfirmModal opened={Boolean(pendingCancel)} title="Cancel order" confirmLabel="Cancel order"
        message={`Cancel order ${shortId(pendingCancel?.orderId)}? Its items return to stock. This cannot be undone.`}
        loading={update.isPending} error={update.error?.message}
        onConfirm={() => update.mutate(pendingCancel)} onClose={() => setPendingCancel(null)} />
    </>
  )
}

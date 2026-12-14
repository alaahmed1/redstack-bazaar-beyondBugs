import { useMemo, useState } from 'react'
import { Alert, Button, Group, Modal, NumberInput, Text } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { scansApi } from '../../api/services'
import { columnHelper } from '../../components/columnHelper'
import { ConfirmModal } from '../../components/ConfirmModal'
import { DataTable } from '../../components/DataTable'
import { ErrorState, LoadingState } from '../../components/States'

const formatDateTime = (value) => (value
  ? new Date(value).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })
  : '-')

// Same limit as ScanCorrectionRequest in the backend.
const MAX_UNITS = 10_000

// A correction changes stock, so every view that shows stock has to refetch.
const STOCK_QUERIES = ['scans', 'product', 'products', 'reports']

function ScanDetails({ scanId }) {
  const queryClient = useQueryClient()
  const scan = useQuery({ queryKey: ['scans', scanId], queryFn: () => scansApi.get(scanId) })
  const [units, setUnits] = useState('')
  const correct = useMutation({
    mutationFn: (correctedUnits) => scansApi.correct(scanId, correctedUnits),
    onSuccess: () => {
      setUnits('')
      for (const key of STOCK_QUERIES) queryClient.invalidateQueries({ queryKey: [key] })
    },
  })

  if (scan.isPending) return <LoadingState label="Loading scan" />
  if (scan.error) return <ErrorState error={scan.error} onRetry={scan.refetch} />

  const s = scan.data
  // Check the text as typed, so "-3" or "2.5" is rejected rather than altered.
  const typed = String(units)
  const whole = /^\d+$/.test(typed)
  const problem = typed === '' ? null
    : !whole ? 'Enter a whole number, 0 or more'
    : Number(typed) > MAX_UNITS ? `Enter ${MAX_UNITS.toLocaleString('en-US')} units or fewer`
    : null
  const valid = whole && problem === null
  const rows = [
    ['Product', s.productName ?? '-'],
    ['Product ID', s.productId ?? '-'],
    ['Units added', s.unitsAdded],
    ['Boxes', s.boxes.join(', ') || '-'],
    ['Scanned by', s.scannedBy ?? '-'],
    ['Source IP', s.sourceIp ?? '-'],
    ['Scanned at', formatDateTime(s.scannedAt)],
  ]
  return (
    <>
      <dl className="bb-specs" style={{ marginTop: 0 }}>
        {rows.map(([label, value]) => <div key={label}><dt>{label}</dt><dd style={{ overflowWrap: 'anywhere' }}>{value}</dd></div>)}
      </dl>
      <form style={{ marginTop: 16 }} onSubmit={(e) => { e.preventDefault(); if (valid && !correct.isPending) correct.mutate(Number(typed)) }}>
        <Group align="flex-start" gap="xs">
          {/* No min, max or character filters: they would silently change what was typed. */}
          <NumberInput label="Corrected units" error={problem} style={{ flex: 1 }}
            value={units} onChange={(value) => { setUnits(value); correct.reset() }} />
          {/* The margin lines the button up with the input, under its label. */}
          <Button type="submit" mt={25} loading={correct.isPending} disabled={!valid}>Save correction</Button>
        </Group>
      </form>
      {correct.error && <Alert mt="sm" color="red" radius="md" role="alert" title="Not corrected">{correct.error.message}</Alert>}
      {correct.data && <Alert mt="sm" color="green" radius="md" role="status">Scan now records {correct.data.unitsAdded} units. Stock was adjusted by the difference.</Alert>}
    </>
  )
}

export function ScanHistory() {
  const queryClient = useQueryClient()
  const scans = useQuery({ queryKey: ['scans'], queryFn: scansApi.list })
  const [openId, setOpenId] = useState(null)
  const [confirmOpen, setConfirmOpen] = useState(false)
  const clear = useMutation({
    mutationFn: scansApi.clear,
    onSuccess: () => {
      setConfirmOpen(false)
      queryClient.invalidateQueries({ queryKey: ['scans'] })
    },
  })

  const columns = useMemo(() => columnHelper.columns([
    columnHelper.accessor('scannedAt', { header: 'Scanned at', cell: (c) => formatDateTime(c.getValue()) }),
    columnHelper.accessor('productName', { header: 'Product', cell: (c) => c.getValue() ?? '-' }),
    columnHelper.accessor('unitsAdded', { header: 'Units' }),
    columnHelper.accessor('scannedBy', { header: 'Scanned by', cell: (c) => c.getValue() ?? '-' }),
    columnHelper.display({
      id: 'actions', header: '',
      cell: ({ row }) => (
        <Group justify="flex-end">
          <Button size="compact-sm" variant="default" onClick={() => setOpenId(row.original.scanId)}
            aria-label={`Details for scan of ${row.original.productName ?? 'unknown product'}, ${formatDateTime(row.original.scannedAt)}`}>Details</Button>
        </Group>
      ),
    }),
  ]), [])

  return (
    <section data-reveal className="bb-card" style={{ marginTop: 24 }} aria-label="Scan history">
      <Group justify="space-between" mb="sm">
        <Text className="bb-heading">Scan history</Text>
        <Button size="compact-sm" variant="default" color="red" disabled={!scans.data?.length}
          onClick={() => { clear.reset(); setConfirmOpen(true) }}>Clear history</Button>
      </Group>
      {scans.isPending ? <LoadingState label="Loading scans" />
        : scans.error ? <ErrorState error={scans.error} onRetry={scans.refetch} />
        : scans.data.length === 0 ? <Text size="sm" c="dimmed">No scans recorded.</Text>
        : <DataTable columns={columns} data={scans.data} caption="Scan history" />}
      <Modal opened={openId !== null} onClose={() => setOpenId(null)} title="Scan details" centered radius="lg">
        {openId && <ScanDetails key={openId} scanId={openId} />}
      </Modal>
      <ConfirmModal opened={confirmOpen} title="Clear scan history" confirmLabel="Clear all history"
        message="Delete every scan record? This cannot be undone. Product stock stays as it is."
        loading={clear.isPending} error={clear.error?.message}
        onConfirm={() => clear.mutate()} onClose={() => setConfirmOpen(false)} />
    </section>
  )
}

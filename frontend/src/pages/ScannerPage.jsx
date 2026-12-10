import { useRef, useState } from 'react'
import { Alert, Badge, Button, Group, Text, TextInput } from '@mantine/core'
import { IconAlertCircle } from '@tabler/icons-react'
import { Link } from 'react-router-dom'
import { ErrorState, LoadingState, UnavailableState } from '../components/States'
import { Money } from '../components/Money'
import { PageHeader } from '../components/PageHeader'
import { StockBadge } from '../components/StatusBadge'
import { useAuth } from '../features/auth/useAuth'
import { useProduct } from '../features/products/queries'
import { extractProductId, SCANNER_ELEMENT_ID, useScanner } from '../features/scanner/useScanner'
import { CATEGORY_LABELS } from '../utils/categories'

function ScannedProduct({ id, canEdit }) {
  const { data, isPending, error, refetch } = useProduct(id)
  if (isPending) return <LoadingState label="Looking up product" />
  if (error) {
    return <ErrorState title={error.status === 404 ? 'Product not found' : 'Lookup failed'}
      error={error.status === 404 ? { message: 'No product exists with that ID.' } : error} onRetry={error.status === 404 ? undefined : refetch} />
  }
  return (
    <div>
      <Text className="bb-eyebrow">( scan )</Text>
      <Text fw={500} size="xl">{data.name}</Text>
      <Text size="xs" c="dimmed" style={{ overflowWrap: 'anywhere' }}>ID {data.id}</Text>
      <Group gap="xs" my="sm"><StockBadge stock={data.stock} /><Badge variant="light" color="gray">{CATEGORY_LABELS[data.category]}</Badge></Group>
      <Group justify="space-between" py="sm" style={{ borderTop: '1px solid var(--border-default)' }}>
        <div><Text fw={500} size="xl">{data.stock}</Text><Text size="xs" c="dimmed">units in stock</Text></div>
        <Money value={data.price} size={18} strong />
      </Group>
      <Group>
        <Button component={Link} to={`/products/${data.id}`} variant="default" size="xs">Open product</Button>
        {canEdit && <Button component={Link} to={`/${canEdit}/products/${data.id}/edit`} size="xs">Edit product</Button>}
      </Group>
    </div>
  )
}

export function ScannerPage() {
  const { user } = useAuth()
  const [productId, setProductId] = useState(null)
  const [message, setMessage] = useState(null)
  const [typed, setTyped] = useState('')
  const fileRef = useRef(null)

  const handleDecoded = (text) => {
    const id = extractProductId(text)
    if (!id) { setProductId(null); setMessage('That code is not a product ID. Product codes in this store are product IDs (UUID).'); return }
    setMessage(null)
    setProductId(id)
  }
  const { active, error, start, stop, switchCamera, scanFile } = useScanner(handleDecoded)
  const editScope = user.role === 'ADMIN' ? 'admin' : null

  return (
    <>
      <PageHeader eyebrow={user.role.toLowerCase()} title="Scanner" />
      <div style={{ marginBottom: 16 }}>
        <UnavailableState title="Stock intake is not enabled yet">
          You can look products up here. Adding stock from a scan is switched off until the server
          limits it to staff and admins and the barcode format is confirmed.
        </UnavailableState>
      </div>
      <div className="bb-two-col" style={{ alignItems: 'start' }}>
        <div data-reveal className="bb-card">
          <div style={{ background: 'var(--brand-primary)', borderRadius: 22, minHeight: 280, display: 'grid', placeItems: 'center', overflow: 'hidden' }}>
            <div id={SCANNER_ELEMENT_ID} style={{ width: '100%' }} />
            {!active && <Text size="sm" p="lg" ta="center" style={{ gridArea: '1 / 1', color: 'var(--text-inverse)' }}>Camera is off. Start the camera to scan a product code.</Text>}
          </div>
          <Group mt="md" gap="xs">
            {active ? <Button variant="default" onClick={stop}>Stop camera</Button> : <Button onClick={start}>Start camera</Button>}
            <Button variant="default" onClick={() => fileRef.current?.click()}>Upload image</Button>
            <Button variant="default" onClick={switchCamera} disabled={!active}>Switch camera</Button>
            <input ref={fileRef} type="file" accept="image/*" hidden aria-label="Upload an image of a code"
              onChange={(e) => { const f = e.target.files?.[0]; if (f) scanFile(f); e.target.value = '' }} />
          </Group>
          {error && <Alert mt="md" color="red" radius="md" icon={<IconAlertCircle size={16} />} role="alert">{error}</Alert>}
          <form style={{ display: 'flex', gap: 8, marginTop: 16 }} onSubmit={(e) => { e.preventDefault(); handleDecoded(typed.trim()) }}>
            <TextInput aria-label="Product ID" placeholder="Or type a product ID" style={{ flex: 1 }} value={typed} onChange={(e) => setTyped(e.currentTarget.value)} />
            <Button type="submit">Look up</Button>
          </form>
          {message && <Text size="sm" c="red" mt="sm" role="alert">{message}</Text>}
        </div>
        <div data-reveal className="bb-card">
          {productId ? <ScannedProduct id={productId} canEdit={editScope} />
            : <Text size="sm" c="dimmed">Scan or enter a product ID to see its stock and price.</Text>}
        </div>
      </div>
    </>
  )
}

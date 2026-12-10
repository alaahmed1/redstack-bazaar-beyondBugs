import { ActionIcon, Button, Group, Text } from '@mantine/core'
import { IconTrash } from '@tabler/icons-react'
import { Link, useNavigate } from 'react-router-dom'
import { EmptyState } from '../components/States'
import { Money } from '../components/Money'
import { PageHeader } from '../components/PageHeader'
import { ProductTile } from '../components/ProductTile'
import { QuantityControl } from '../components/QuantityControl'
import { useAuth } from '../features/auth/useAuth'
import { useCart } from '../features/cart/useCart'

export function CartPage() {
  const { lines, subtotal, count, setQuantity, removeProduct } = useCart()
  const { user } = useAuth()
  const navigate = useNavigate()

  if (lines.length === 0) {
    return <EmptyState title="Your cart is empty" description="Add products from the catalog to start an order." actionLabel="Browse catalog" actionTo="/catalog" />
  }

  const proceed = () => {
    if (!user) navigate('/login', { state: { from: '/checkout' } })
    else navigate('/checkout')
  }

  return (
    <>
      <PageHeader eyebrow={`${count} items`} title="Cart" />
      <div className="bb-two-col">
        <div style={{ display: 'grid', gap: 12 }}>
          {lines.map((line) => (
            <div key={line.productId} data-reveal className="bb-card" style={{ padding: 14, display: 'flex', gap: 16, alignItems: 'center', flexWrap: 'wrap' }}>
              <div style={{ width: 96 }}><ProductTile category={line.category} height={72} label={line.name} /></div>
              <div style={{ flex: 1, minWidth: 160 }}>
                <Text component={Link} to={`/products/${line.productId}`} fw={500} style={{ color: 'inherit', textDecoration: 'none' }}>{line.name}</Text>
                <div><Money value={line.price} size={13} /></div>
              </div>
              <QuantityControl value={line.quantity} max={line.stock} onChange={(q) => setQuantity(line.productId, q)} label={`quantity of ${line.name}`} />
              <div style={{ width: 110, textAlign: 'right' }}><Money value={Number(line.price) * line.quantity} strong /></div>
              <ActionIcon variant="subtle" color="red" aria-label={`Remove ${line.name}`} onClick={() => removeProduct(line.productId)}>
                <IconTrash size={18} />
              </ActionIcon>
            </div>
          ))}
        </div>
        <div data-reveal className="bb-card" style={{ alignSelf: 'start' }}>
          <Text className="bb-heading" mb="sm">Summary</Text>
          <Group justify="space-between"><Text size="sm" c="dimmed">Subtotal</Text><Money value={subtotal} /></Group>
          <Text size="xs" c="dimmed" mt="xs">Category fees and VAT are calculated by the server when you place the order.</Text>
          <Button fullWidth mt="lg" onClick={proceed}>{user ? 'Checkout' : 'Sign in to checkout'}</Button>
          {user && user.role !== 'CUSTOMER' && <Text size="xs" c="red" mt="xs">Only customer accounts can place orders.</Text>}
        </div>
      </div>
    </>
  )
}

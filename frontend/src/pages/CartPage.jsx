import { Button, Text } from '@mantine/core'
import { useNavigate } from 'react-router-dom'
import { EmptyState } from '../components/States'
import { PageHeader } from '../components/PageHeader'
import { useAuth } from '../features/auth/useAuth'
import { CartLineItem } from '../features/cart/CartLineItem'
import { OrderTotals } from '../features/cart/OrderTotals'
import { useCart } from '../features/cart/useCart'
import { useCartAvailability } from '../features/cart/useCartAvailability'

export function CartPage() {
  const { lines, totals, count } = useCart()
  const { isUnavailable, hasIssues } = useCartAvailability()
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
            <div key={line.productId} data-reveal className="bb-card" style={{ padding: 14 }}>
              <CartLineItem line={line} unavailable={isUnavailable(line.productId)} />
            </div>
          ))}
        </div>
        <div data-reveal className="bb-card" style={{ alignSelf: 'start' }}>
          <Text className="bb-heading" mb="sm">Summary</Text>
          <OrderTotals totals={totals} />
          <Button fullWidth mt="lg" onClick={proceed} disabled={hasIssues}>{user ? 'Checkout' : 'Sign in to checkout'}</Button>
          {hasIssues && <Text size="xs" c="red" mt="xs">Fix the items marked in your cart before checking out.</Text>}
          {user && user.role !== 'CUSTOMER' && <Text size="xs" c="red" mt="xs">Only customer accounts can place orders.</Text>}
        </div>
      </div>
    </>
  )
}

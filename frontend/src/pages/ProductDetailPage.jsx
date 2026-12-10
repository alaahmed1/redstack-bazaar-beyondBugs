import { useState } from 'react'
import { Alert, Button, Group, Text } from '@mantine/core'
import { IconCheck } from '@tabler/icons-react'
import { Link, useParams } from 'react-router-dom'
import { ErrorState, LoadingState } from '../components/States'
import { Money } from '../components/Money'
import { ProductTile } from '../components/ProductTile'
import { QuantityControl } from '../components/QuantityControl'
import { StockBadge } from '../components/StatusBadge'
import { useAuth } from '../features/auth/useAuth'
import { useCart } from '../features/cart/useCart'
import { useProduct } from '../features/products/queries'
import { RelatedProducts } from '../features/products/RelatedProducts'
import { CATEGORY_LABELS, MAX_QUANTITY_PER_PRODUCT } from '../utils/categories'

// Keyed by id so quantity and the "added" notice reset when a related product is opened.
export function ProductDetailPage() {
  const { id } = useParams()
  return <ProductDetail key={id} id={id} />
}

function ProductDetail({ id }) {
  const { data: product, isPending, error, refetch } = useProduct(id)
  const { user } = useAuth()
  const { lines, addProduct } = useCart()
  const [quantity, setQuantity] = useState(1)
  const [added, setAdded] = useState(false)

  if (isPending) return <LoadingState label="Loading product" />
  if (error) {
    return <ErrorState error={error.status === 404 ? { message: 'This product no longer exists.' } : error}
      onRetry={error.status === 404 ? undefined : refetch} title="Could not load product" />
  }

  const canBuy = !user || user.role === 'CUSTOMER'
  const inCart = lines.find((l) => l.productId === product.id)?.quantity ?? 0
  const remaining = Math.max(0, Math.min(product.stock, MAX_QUANTITY_PER_PRODUCT) - inCart)
  const chosen = Math.min(quantity, remaining)
  const details = [
    product.size && ['Size', product.size],
    product.warrantyMonths != null && ['Warranty', `${product.warrantyMonths} months`],
    product.material && ['Material', product.material],
    product.minAge != null && ['Minimum age', `${product.minAge}+`],
  ].filter(Boolean)

  return (
    <>
    <div className="bb-pdp">
      <div data-reveal className="bb-pdp__media">
        <ProductTile category={product.category} label={product.name} />
      </div>
      <div data-reveal style={{ minWidth: 0 }}>
        <Group justify="space-between">
          <p className="bb-mono">{CATEGORY_LABELS[product.category]}</p>
          <StockBadge stock={product.stock} />
        </Group>
        <h1 className="bb-display bb-pdp__name">{product.name}</h1>
        <Money value={product.price} size={28} strong />
        {product.description && <Text mt="md">{product.description}</Text>}
        <div className="bb-card bb-glossy bb-buy">
          {!canBuy ? (
            <Text size="sm" c="dimmed">Only customer accounts can place orders.</Text>
          ) : product.stock <= 0 ? (
            <Text size="sm" c="red">This product is sold out.</Text>
          ) : remaining === 0 ? (
            <Text size="sm">All the stock you can order is already in your cart. <Link to="/cart">View cart</Link></Text>
          ) : (
            <>
              <Group>
                <QuantityControl value={chosen} max={remaining} onChange={setQuantity} label="quantity" />
                <Button size="md" style={{ flex: '1 1 160px' }} onClick={() => { addProduct(product, chosen); setAdded(true) }}>Add to cart</Button>
              </Group>
              <Text size="xs" c="dimmed" mt="xs">{product.stock} units available</Text>
            </>
          )}
          {added && (
            <Alert mt="md" color="green" radius="md" icon={<IconCheck size={16} />} role="status">
              Added to your cart. <Link to="/cart">View cart</Link>
            </Alert>
          )}
        </div>
        {details.length > 0 && (
          <dl className="bb-specs">
            {details.map(([label, value]) => (
              <div key={label}>
                <dt>{label}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
        )}
      </div>
    </div>
    <RelatedProducts category={product.category} excludeId={product.id} />
    </>
  )
}

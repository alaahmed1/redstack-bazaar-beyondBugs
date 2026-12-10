import { useEffect, useState } from 'react'
import { Button, Group, Text } from '@mantine/core'
import { IconCheck, IconShoppingCartPlus } from '@tabler/icons-react'
import { Link } from 'react-router-dom'
import { Money } from '../../components/Money'
import { ProductTile } from '../../components/ProductTile'
import { StockBadge } from '../../components/StatusBadge'
import { CATEGORY_LABELS, MAX_QUANTITY_PER_PRODUCT } from '../../utils/categories'
import { useAuth } from '../auth/useAuth'
import { useCart } from '../cart/useCart'

const ADDED_MS = 1400

export function ProductCard({ product }) {
  const { lines, addProduct } = useCart()
  const { user } = useAuth()
  const [added, setAdded] = useState(false)
  const soldOut = product.stock <= 0
  const canBuy = !user || user.role === 'CUSTOMER'
  const inCart = lines.find((l) => l.productId === product.id)?.quantity ?? 0
  // The cart clamps silently, so block the button once nothing more can be added.
  const full = !soldOut && inCart >= Math.min(product.stock, MAX_QUANTITY_PER_PRODUCT)

  useEffect(() => {
    if (!added) return undefined
    const timer = setTimeout(() => setAdded(false), ADDED_MS)
    return () => clearTimeout(timer)
  }, [added])

  return (
    <div data-reveal style={{ height: '100%' }}>
      <article className="bb-product__card">
        <div className="bb-product__media">
          <ProductTile category={product.category} label={product.name} />
          <span className="bb-product__stock"><StockBadge stock={product.stock} /></span>
        </div>
        <div className="bb-product__body">
          <p className="bb-mono bb-product__category">{CATEGORY_LABELS[product.category] ?? product.category}</p>
          <Text fw={500} lineClamp={2} className="bb-product__name">
            <Link to={`/products/${product.id}`} className="bb-product__link" title={product.name}>{product.name}</Link>
          </Text>
          <Group justify="space-between" mt="xs" wrap="nowrap" align="center">
            <Money value={product.price} size={17} strong />
            {canBuy && (
              <Button size="compact-sm" variant={added ? 'light' : 'default'} className="bb-product__add" disabled={soldOut || full}
                leftSection={added ? <IconCheck size={14} /> : <IconShoppingCartPlus size={14} />}
                aria-label={soldOut ? `${product.name} is sold out` : full ? `All available ${product.name} is in your cart` : `Add ${product.name} to cart`}
                onClick={() => { addProduct(product, 1); setAdded(true) }}>
                {added ? 'Added' : full ? 'In cart' : 'Add'}
              </Button>
            )}
          </Group>
        </div>
      </article>
    </div>
  )
}

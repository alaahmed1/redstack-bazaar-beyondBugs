import { ActionIcon, Text } from '@mantine/core'
import { IconTrash } from '@tabler/icons-react'
import { Link } from 'react-router-dom'
import { Money } from '../../components/Money'
import { ProductTile } from '../../components/ProductTile'
import { QuantityControl } from '../../components/QuantityControl'
import { MAX_QUANTITY_PER_PRODUCT } from '../../utils/categories'
import { lineIssue } from './cartLines'
import { lineSubtotal } from './pricing'
import { useCart } from './useCart'

// One editable cart line, shared by the cart and the checkout review.
export function CartLineItem({ line, unavailable = false }) {
  const { setQuantity, removeProduct } = useCart()
  const issue = lineIssue(line, unavailable)
  const max = Math.min(line.stock, MAX_QUANTITY_PER_PRODUCT)

  return (
    <div role="group" aria-label={line.name} style={{ display: 'flex', gap: 16, alignItems: 'center', flexWrap: 'wrap' }}>
      <div style={{ width: 72 }}><ProductTile category={line.category} height={56} label={line.name} /></div>
      <div style={{ flex: 1, minWidth: 150 }}>
        <Text component={Link} to={`/products/${line.productId}`} fw={500} style={{ color: 'inherit', textDecoration: 'none' }}>{line.name}</Text>
        <div><Money value={line.price} size={13} /> <Text span size="xs" c="dimmed">each</Text></div>
        {issue
          ? <Text size="xs" c="red" role="alert">{issue}</Text>
          : line.quantity >= line.stock && <Text size="xs" c="dimmed">No more in stock: all {line.stock} are in your cart.</Text>}
      </div>
      <QuantityControl value={line.quantity} max={max} onChange={(q) => setQuantity(line.productId, q)} label={`quantity of ${line.name}`} />
      <div style={{ width: 110, textAlign: 'right' }}><Money value={lineSubtotal(line)} strong /></div>
      <ActionIcon variant="subtle" color="red" aria-label={`Remove ${line.name}`} onClick={() => removeProduct(line.productId)}>
        <IconTrash size={18} />
      </ActionIcon>
    </div>
  )
}

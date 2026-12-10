import { useCallback, useEffect, useMemo, useState } from 'react'
import { MAX_QUANTITY_PER_PRODUCT } from '../../utils/categories'
import { CartContext } from './cartContext'

const KEY = 'bb.cart'

function load() {
  try {
    const parsed = JSON.parse(localStorage.getItem(KEY) ?? '[]')
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

const clamp = (quantity, stock) =>
  Math.max(1, Math.min(quantity, MAX_QUANTITY_PER_PRODUCT, stock > 0 ? stock : 1))

// Cart lines keep a display snapshot; the server prices the order at checkout.
export function CartProvider({ children }) {
  const [lines, setLines] = useState(load)

  useEffect(() => { localStorage.setItem(KEY, JSON.stringify(lines)) }, [lines])

  const addProduct = useCallback((product, quantity = 1) => {
    setLines((current) => {
      const existing = current.find((l) => l.productId === product.id)
      if (existing) {
        return current.map((l) => l.productId === product.id
          ? { ...l, stock: product.stock, price: product.price, quantity: clamp(l.quantity + quantity, product.stock) }
          : l)
      }
      return [...current, {
        productId: product.id, name: product.name, category: product.category,
        price: product.price, stock: product.stock, quantity: clamp(quantity, product.stock),
      }]
    })
  }, [])

  const setQuantity = useCallback((productId, quantity) => {
    setLines((current) => current.map((l) =>
      l.productId === productId ? { ...l, quantity: clamp(quantity, l.stock) } : l))
  }, [])

  const removeProduct = useCallback((productId) => {
    setLines((current) => current.filter((l) => l.productId !== productId))
  }, [])

  const clear = useCallback(() => setLines([]), [])

  const value = useMemo(() => ({
    lines,
    count: lines.reduce((sum, l) => sum + l.quantity, 0),
    subtotal: lines.reduce((sum, l) => sum + Number(l.price) * l.quantity, 0),
    addProduct, setQuantity, removeProduct, clear,
  }), [lines, addProduct, setQuantity, removeProduct, clear])

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}

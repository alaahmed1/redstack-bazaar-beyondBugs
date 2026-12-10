import { useCallback, useEffect, useMemo, useState } from 'react'
import { useAuth } from '../auth/useAuth'
import { CartContext } from './cartContext'
import { cartKey, clampQuantity as clamp, loadCart, saveCart } from './cartStorage'

const open = (key) => ({ key, lines: loadCart(key) })

// Cart lines keep a display snapshot; the server prices the order at checkout.
export function CartProvider({ children }) {
  const { user } = useAuth()
  const key = cartKey(user?.id)
  const [cart, setCart] = useState(() => open(key))

  // Switch carts during render, so another account's lines are never painted or saved.
  if (cart.key !== key) setCart(open(key))
  const { lines } = cart

  useEffect(() => { saveCart(cart.key, cart.lines) }, [cart])

  const setLines = useCallback((update) => {
    setCart((current) => ({ ...current, lines: update(current.lines) }))
  }, [])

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
  }, [setLines])

  const setQuantity = useCallback((productId, quantity) => {
    setLines((current) => current.map((l) =>
      l.productId === productId ? { ...l, quantity: clamp(quantity, l.stock) } : l))
  }, [setLines])

  const removeProduct = useCallback((productId) => {
    setLines((current) => current.filter((l) => l.productId !== productId))
  }, [setLines])

  const clear = useCallback(() => setLines(() => []), [setLines])

  const value = useMemo(() => ({
    lines,
    count: lines.reduce((sum, l) => sum + l.quantity, 0),
    subtotal: lines.reduce((sum, l) => sum + Number(l.price) * l.quantity, 0),
    addProduct, setQuantity, removeProduct, clear,
  }), [lines, addProduct, setQuantity, removeProduct, clear])

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}

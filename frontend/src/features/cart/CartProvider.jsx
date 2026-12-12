import { useCallback, useEffect, useMemo, useState } from 'react'
import { useAuth } from '../auth/useAuth'
import { CartContext } from './cartContext'
import { addLine, refreshLines, removeLine, setLineQuantity } from './cartLines'
import { cartKey, loadCart, saveCart } from './cartStorage'
import { cartTotals } from './pricing'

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
    setLines((current) => addLine(current, product, quantity))
  }, [setLines])

  const setQuantity = useCallback((productId, quantity) => {
    setLines((current) => setLineQuantity(current, productId, quantity))
  }, [setLines])

  const removeProduct = useCallback((productId) => {
    setLines((current) => removeLine(current, productId))
  }, [setLines])

  const refreshProducts = useCallback((products) => {
    setCart((current) => {
      const next = refreshLines(current.lines, products)
      return next === current.lines ? current : { ...current, lines: next }
    })
  }, [])

  const clear = useCallback(() => setLines(() => []), [setLines])

  const value = useMemo(() => ({
    lines,
    count: lines.reduce((sum, l) => sum + l.quantity, 0),
    totals: cartTotals(lines),
    addProduct, setQuantity, removeProduct, refreshProducts, clear,
  }), [lines, addProduct, setQuantity, removeProduct, refreshProducts, clear])

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}

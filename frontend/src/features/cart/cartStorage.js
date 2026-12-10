import { MAX_QUANTITY_PER_PRODUCT } from '../../utils/categories.js'

// Carts are stored per account so one person never sees another's cart in a shared browser.
// Signed-out visitors share the guest cart, which moves to the account at customer sign-in.
const GUEST_KEY = 'bb.cart'

export const cartKey = (userId) => (userId ? `${GUEST_KEY}:${userId}` : GUEST_KEY)

// Always a whole number from 1 up to the stock (and the server's per-product limit).
export const clampQuantity = (quantity, stock) =>
  Math.max(1, Math.min(Math.trunc(quantity) || 1, MAX_QUANTITY_PER_PRODUCT, stock > 0 ? stock : 1))

const isLine = (line) => typeof line?.productId === 'string' && typeof line.name === 'string' && Number(line.price) > 0

// Storage can be stale or edited by hand, so no quantity from it reaches checkout unchecked.
// It is not reduced to the stock here: the cart tells the customer instead of changing it silently.
const restoreLine = (line) => ({
  ...line,
  stock: Number.isInteger(line.stock) && line.stock > 0 ? line.stock : 0,
  quantity: clampQuantity(Number(line.quantity), MAX_QUANTITY_PER_PRODUCT),
})

export function loadCart(key) {
  try {
    const parsed = JSON.parse(localStorage.getItem(key) ?? '[]')
    return Array.isArray(parsed) ? parsed.filter(isLine).map(restoreLine) : []
  } catch {
    return []
  }
}

export const saveCart = (key, lines) => localStorage.setItem(key, JSON.stringify(lines))

export const removeCart = (userId) => localStorage.removeItem(cartKey(userId))

export function adoptGuestCart(userId) {
  const guest = loadCart(GUEST_KEY)
  if (guest.length === 0) return
  const own = loadCart(cartKey(userId))
  const merged = own.map((line) => {
    const extra = guest.find((g) => g.productId === line.productId)
    // The guest line is the newer snapshot of price and stock.
    return extra ? { ...extra, quantity: clampQuantity(line.quantity + extra.quantity, extra.stock) } : line
  })
  const added = guest.filter((g) => !own.some((line) => line.productId === g.productId))
  saveCart(cartKey(userId), [...merged, ...added])
  localStorage.removeItem(GUEST_KEY)
}

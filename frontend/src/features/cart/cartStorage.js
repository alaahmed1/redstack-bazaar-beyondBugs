import { MAX_QUANTITY_PER_PRODUCT } from '../../utils/categories'

// Carts are stored per account so one person never sees another's cart in a shared browser.
// Signed-out visitors share the guest cart, which moves to the account at customer sign-in.
const GUEST_KEY = 'bb.cart'

export const cartKey = (userId) => (userId ? `${GUEST_KEY}:${userId}` : GUEST_KEY)

export const clampQuantity = (quantity, stock) =>
  Math.max(1, Math.min(quantity, MAX_QUANTITY_PER_PRODUCT, stock > 0 ? stock : 1))

export function loadCart(key) {
  try {
    const parsed = JSON.parse(localStorage.getItem(key) ?? '[]')
    return Array.isArray(parsed) ? parsed : []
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

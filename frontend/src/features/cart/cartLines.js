// Pure operations on cart lines. Each returns a new array and leaves the input untouched.
import { clampQuantity } from './cartStorage.js'

export function addLine(lines, product, quantity = 1) {
  const existing = lines.find((l) => l.productId === product.id)
  if (existing) {
    return lines.map((l) => l.productId === product.id
      ? { ...l, stock: product.stock, price: product.price, quantity: clampQuantity(l.quantity + quantity, product.stock) }
      : l)
  }
  return [...lines, {
    productId: product.id, name: product.name, category: product.category,
    price: product.price, stock: product.stock, quantity: clampQuantity(quantity, product.stock),
  }]
}

export const setLineQuantity = (lines, productId, quantity) =>
  lines.map((l) => l.productId === productId ? { ...l, quantity: clampQuantity(quantity, l.stock) } : l)

export const removeLine = (lines, productId) => lines.filter((l) => l.productId !== productId)

const FRESH_FIELDS = ['name', 'category', 'price', 'stock']

// Apply the server's current details without touching quantities.
// Returns the same array when nothing changed, so callers can skip a re-render.
export function refreshLines(lines, products) {
  let changed = false
  const next = lines.map((line) => {
    const product = products.find((p) => p.id === line.productId)
    if (!product || FRESH_FIELDS.every((field) => product[field] === line[field])) return line
    changed = true
    return { ...line, ...Object.fromEntries(FRESH_FIELDS.map((field) => [field, product[field]])) }
  })
  return changed ? next : lines
}

// Why this line cannot be ordered as it stands, or null when it can.
export function lineIssue(line, unavailable = false) {
  if (unavailable) return 'This product is no longer available. Remove it to continue.'
  if (line.stock <= 0) return 'This product is sold out. Remove it to continue.'
  if (line.quantity > line.stock) return `Not enough stock: only ${line.stock} left. Reduce the quantity to continue.`
  return null
}

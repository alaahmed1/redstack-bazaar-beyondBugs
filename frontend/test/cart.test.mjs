import assert from 'node:assert/strict'
import test from 'node:test'
import { addLine, lineIssue, refreshLines, removeLine, setLineQuantity } from '../src/features/cart/cartLines.js'
import { cartKey, loadCart, saveCart } from '../src/features/cart/cartStorage.js'
import { cartTotals, lineSubtotal } from '../src/features/cart/pricing.js'
import { canCustomerCancel } from '../src/utils/orderStatus.js'

const product = (id, over = {}) => ({ id, name: `Product ${id}`, category: 'TOYS', price: 5.25, stock: 3, ...over })
const cartOf = (...products) => products.reduce((lines, p) => addLine(lines, p), [])
const ids = (lines) => lines.map((l) => l.productId)

const store = new Map()
globalThis.localStorage = {
  getItem: (key) => store.get(key) ?? null,
  setItem: (key, value) => store.set(key, String(value)),
  removeItem: (key) => store.delete(key),
}

test('removing one item keeps the others', () => {
  const lines = cartOf(product('a'), product('b'), product('c'))
  assert.deepEqual(ids(removeLine(lines, 'b')), ['a', 'c'])
  assert.equal(lines.length, 3, 'the original array is untouched')
})

test('removing the final item leaves an empty cart with zero totals', () => {
  const lines = removeLine(cartOf(product('a')), 'a')
  assert.deepEqual(lines, [])
  assert.deepEqual(cartTotals(lines), { subtotal: 0, fees: 0, vat: 0, total: 0 })
})

test('quantity can be increased', () => {
  assert.equal(setLineQuantity(cartOf(product('a')), 'a', 2)[0].quantity, 2)
})

test('quantity can be decreased but never below one', () => {
  const lines = setLineQuantity(cartOf(product('a')), 'a', 3)
  assert.equal(setLineQuantity(lines, 'a', 2)[0].quantity, 2)
  for (const invalid of [0, -4, Number.NaN]) {
    assert.equal(setLineQuantity(lines, 'a', invalid)[0].quantity, 1, String(invalid))
  }
})

test('quantity cannot exceed the available stock', () => {
  const lines = cartOf(product('a', { stock: 3 }))
  assert.equal(setLineQuantity(lines, 'a', 99)[0].quantity, 3)
  assert.equal(addLine(lines, product('a', { stock: 3 }), 99)[0].quantity, 3)
  assert.equal(setLineQuantity(lines, 'a', 2.9)[0].quantity, 2, 'whole units only')
})

test('stock that drops below the cart quantity is reported, not silently changed', () => {
  const lines = setLineQuantity(cartOf(product('a', { stock: 3 })), 'a', 3)
  const [short] = refreshLines(lines, [product('a', { stock: 2 })])
  assert.equal(short.quantity, 3)
  assert.match(lineIssue(short), /only 2 left/)
  assert.match(lineIssue(refreshLines(lines, [product('a', { stock: 0 })])[0]), /sold out/)
  assert.match(lineIssue(lines[0], true), /no longer available/)
  assert.equal(lineIssue(lines[0]), null)
})

test('refreshing with unchanged details returns the same array', () => {
  const lines = cartOf(product('a'))
  assert.equal(refreshLines(lines, [product('a')]), lines)
})

test('totals follow the server rules and update with the cart', () => {
  const toys = cartOf(product('a', { price: 5.25 }))
  assert.deepEqual(cartTotals(setLineQuantity(toys, 'a', 2)), { subtotal: 10.5, fees: 0, vat: 0.525, total: 11.025 })

  // Electronics add 2% of the line; furniture adds a flat 5 per line, whatever the quantity.
  let lines = cartOf(
    product('e', { category: 'ELECTRONICS', price: 100, stock: 9 }),
    product('f', { category: 'FURNITURE', price: 40, stock: 9 }),
  )
  lines = setLineQuantity(lines, 'f', 3)
  assert.deepEqual(cartTotals(lines), { subtotal: 220, fees: 7, vat: 11.35, total: 238.35 })
  assert.deepEqual(cartTotals(removeLine(lines, 'f')), { subtotal: 100, fees: 2, vat: 5.1, total: 107.1 })
})

test('amounts round half up to three decimals like the server', () => {
  // 2% of 1.025 is 0.0205, which rounds to 0.021; 5% of 1.046 is 0.0523.
  assert.deepEqual(cartTotals(cartOf(product('e', { category: 'ELECTRONICS', price: 1.025 }))),
    { subtotal: 1.025, fees: 0.021, vat: 0.052, total: 1.098 })
  assert.equal(lineSubtotal({ price: 0.1, quantity: 3 }), 0.3)
})

test('the cart survives navigation and refresh, per account', () => {
  const lines = setLineQuantity(cartOf(product('a'), product('b')), 'b', 2)
  saveCart(cartKey('u1'), lines)
  assert.deepEqual(loadCart(cartKey('u1')), lines)
  assert.deepEqual(loadCart(cartKey('u2')), [])
  saveCart(cartKey('u1'), removeLine(lines, 'a'))
  assert.deepEqual(ids(loadCart(cartKey('u1'))), ['b'])
})

test('invalid stored quantities never reach checkout', () => {
  const line = cartOf(product('a'))[0]
  saveCart('bb.cart', [
    { ...line, productId: 'zero', quantity: 0 },
    { ...line, productId: 'negative', quantity: -2 },
    { ...line, productId: 'fraction', quantity: 2.7 },
    { ...line, productId: 'text', quantity: 'many' },
    { ...line, productId: 'huge', quantity: 999999 },
    null,
    { quantity: 1 },
  ])
  assert.deepEqual(loadCart('bb.cart').map((l) => l.quantity), [1, 1, 2, 1, 10000])
})

test('cancellation is offered only before an order ships', () => {
  assert.equal(canCustomerCancel('PLACED'), true)
  assert.equal(canCustomerCancel('PAID'), true)
  for (const status of ['SHIPPED', 'DELIVERED', 'CANCELLED', 'UNKNOWN']) {
    assert.equal(canCustomerCancel(status), false, status)
  }
})

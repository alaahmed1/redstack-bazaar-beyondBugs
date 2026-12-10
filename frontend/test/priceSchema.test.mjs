import assert from 'node:assert/strict'
import test from 'node:test'
import { MAX_PRICE, priceSchema } from '../src/features/products/priceSchema.js'

const message = (input) => priceSchema.safeParse(input).error?.issues[0].message

test('accepts up to three decimals, as number or string', () => {
  for (const input of [0.001, 1, 1.2, 1.25, 1.255, '1.255', '1.2500']) {
    assert.equal(priceSchema.safeParse(input).success, true, String(input))
  }
})

test('treats surplus zeros as the same price', () => {
  assert.equal(priceSchema.parse('1.2500'), 1.25)
  assert.equal(priceSchema.parse('1.255000'), 1.255)
})

test('rejects four or more decimals', () => {
  // The last two would become 1.25 and the maximum if converted to a number first.
  for (const input of [1.2555, '1.2555', 0.0001, 0.0000001, '1.2500000000000000001', '999999999999.9990000001']) {
    assert.equal(message(input), 'At most 3 decimal places', String(input))
  }
})

test('accepts the maximum without changing it and rejects anything above', () => {
  assert.equal(priceSchema.parse(String(MAX_PRICE)), MAX_PRICE)
  assert.equal(JSON.stringify(MAX_PRICE), '999999999999.999')
  for (const input of [1_000_000_000_000, '9999999999999999.999', 1e21]) {
    assert.equal(message(input), 'Price is too large', String(input))
  }
})

test('rejects empty, zero, negative and non-numeric input', () => {
  for (const input of ['', 0, '0', -1, 'abc', NaN, Infinity]) {
    assert.equal(priceSchema.safeParse(input).success, false, String(input))
  }
})

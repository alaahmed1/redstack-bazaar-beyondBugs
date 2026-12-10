import { z } from 'zod'

// Same limit as the backend: 12 whole digits and 3 decimals. A JavaScript number
// holds every value in that range without changing it.
export const MAX_PRICE = 999_999_999_999.999

const PLAIN_DECIMAL = /^\+?\d*(\.\d*)?$/

// Checked on the text, before converting: Number('1.2500000000000000001') is 1.25,
// so converting first would silently drop digits the user typed.
export const priceSchema = z.union([z.number(), z.string()])
  .transform((input, ctx) => {
    const text = String(input).trim()
    const value = Number(text)
    const fail = (message) => {
      ctx.addIssue({ code: 'custom', message })
      return z.NEVER
    }
    if (text === '' || !(value > 0)) return fail('Price must be greater than 0')
    if (value > MAX_PRICE) return fail('Price is too large')
    // Trailing zeros do not count: 1.2500 is 1.25.
    const decimals = (text.split('.')[1] ?? '').replace(/0+$/, '')
    if (!PLAIN_DECIMAL.test(text) || decimals.length > 3) return fail('At most 3 decimal places')
    return value
  })

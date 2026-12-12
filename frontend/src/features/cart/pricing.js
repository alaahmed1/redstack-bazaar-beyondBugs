// A preview of the server's money rules (ElectronicsRule, FurnitureRule, InvoiceBuilder),
// so the total is visible before ordering. The server's invoice is always the final figure.
// Amounts are whole baisa (1 OMR = 1000) in BigInt, so rounding matches the server exactly.
const toBaisa = (omr) => BigInt(Math.round(Number(omr) * 1000))
const toOmr = (baisa) => Number(baisa) / 1000

// Rounds half up, like the server.
const percentOf = (baisa, percent) => (baisa * percent + 50n) / 100n

const VAT_PERCENT = 5n
const LINE_FEES = {
  ELECTRONICS: (subtotal) => percentOf(subtotal, 2n),
  FURNITURE: () => 5000n, // 5 OMR per order line
}

const lineBaisa = (line) => toBaisa(line.price) * BigInt(line.quantity)

export const lineSubtotal = (line) => toOmr(lineBaisa(line))

export function cartTotals(lines) {
  let subtotal = 0n
  let fees = 0n
  for (const line of lines) {
    const amount = lineBaisa(line)
    subtotal += amount
    fees += LINE_FEES[line.category]?.(amount) ?? 0n
  }
  const vat = percentOf(subtotal + fees, VAT_PERCENT)
  return { subtotal: toOmr(subtotal), fees: toOmr(fees), vat: toOmr(vat), total: toOmr(subtotal + fees + vat) }
}

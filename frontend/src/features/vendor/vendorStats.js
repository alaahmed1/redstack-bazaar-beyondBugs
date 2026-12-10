import { CATEGORY_LABELS } from '../../utils/categories'

// Derives dashboard figures from the real GET /orders/vendor lines. Nothing here is estimated.
export function summariseVendorLines(lines) {
  const orders = new Map()
  const byCategory = new Map()
  let units = 0
  let itemsSales = 0
  let fees = 0
  for (const line of lines) {
    units += line.quantity
    itemsSales += Number(line.lineSubtotal)
    fees += Number(line.lineFee)
    orders.set(line.orderId, line.orderStatus)
    byCategory.set(line.category, (byCategory.get(line.category) ?? 0) + Number(line.lineSubtotal))
  }
  const byStatus = {}
  orders.forEach((status) => { byStatus[status] = (byStatus[status] ?? 0) + 1 })
  return {
    lineCount: lines.length,
    orderCount: orders.size,
    units,
    itemsSales,
    fees,
    byStatus,
    categorySales: [...byCategory].map(([category, value]) => ({ label: CATEGORY_LABELS[category] ?? category, value })),
  }
}

// The single place that formats OMR amounts (three decimals, grouped thousands).
export function formatAmount(value) {
  const number = Number(value)
  if (!Number.isFinite(number)) return '0.000'
  return number.toLocaleString('en-US', {
    minimumFractionDigits: 3,
    maximumFractionDigits: 3,
  })
}

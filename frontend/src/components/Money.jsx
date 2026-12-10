import { formatAmount } from '../utils/currency'

// The only way prices are rendered. Uses the supplied OMR symbol images.
// tone="dark" = black symbol (light backgrounds), tone="light" = white symbol.
export function Money({ value, size = 14, weight = 'regular', tone = 'dark', strong = false }) {
  const symbol = `/assets/omr-${weight === 'heavy' ? 'heavy' : 'regular'}-${tone === 'light' ? 'white' : 'black'}.png`
  const amount = formatAmount(value)
  return (
    <span
      style={{
        display: 'inline-flex', alignItems: 'center', gap: '0.28em', whiteSpace: 'nowrap',
        fontSize: size, fontWeight: strong ? 500 : 'inherit', fontVariantNumeric: 'tabular-nums',
        color: tone === 'light' ? 'var(--text-inverse)' : 'inherit',
      }}
    >
      <img src={symbol} alt="" aria-hidden="true" style={{ height: '0.72em', width: 'auto' }} />
      <span aria-label={`${amount} Omani rial`}>{amount}</span>
    </span>
  )
}

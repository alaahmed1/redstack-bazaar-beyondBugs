import { Text } from '@mantine/core'

// Summary tile: Tabler icon in a brand-colour badge, label, value.
export function VendorStat({ icon: Icon, label, tone = 'plum', children, hint }) {
  return (
    <div data-reveal className="bb-card bb-glossy bb-vstat">
      <span className={`bb-iconbadge bb-iconbadge--${tone}`}><Icon size={20} stroke={1.6} aria-hidden="true" /></span>
      <div style={{ minWidth: 0 }}>
        <Text size="sm" c="dimmed">{label}</Text>
        <div className="bb-vstat__value">{children}</div>
        {hint && <Text size="xs" c="dimmed">{hint}</Text>}
      </div>
    </div>
  )
}

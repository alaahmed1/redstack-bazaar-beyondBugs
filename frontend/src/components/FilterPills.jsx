import { Button, Group } from '@mantine/core'

// Prototype-style pill filters (a single-choice group of toggle buttons).
export function FilterPills({ options, value, onChange, label }) {
  return (
    <Group gap="xs" role="group" aria-label={label}>
      {options.map((o) => (
        <Button key={o.value} size="compact-sm" variant="default" className="bb-pill" aria-pressed={value === o.value}
          onClick={() => onChange(o.value)}>
          {o.label}
        </Button>
      ))}
    </Group>
  )
}

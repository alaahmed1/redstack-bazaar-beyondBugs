import { ActionIcon, Group, Text } from '@mantine/core'
import { IconMinus, IconPlus } from '@tabler/icons-react'

export function QuantityControl({ value, min = 1, max, onChange, label = 'quantity' }) {
  return (
    <Group gap="xs" wrap="nowrap">
      <ActionIcon variant="default" radius="xl" aria-label={`Decrease ${label}`} disabled={value <= min} onClick={() => onChange(value - 1)}>
        <IconMinus size={14} />
      </ActionIcon>
      <Text fw={500} w={32} ta="center" aria-live="polite">{value}</Text>
      <ActionIcon variant="default" radius="xl" aria-label={`Increase ${label}`} disabled={max != null && value >= max} onClick={() => onChange(value + 1)}>
        <IconPlus size={14} />
      </ActionIcon>
    </Group>
  )
}

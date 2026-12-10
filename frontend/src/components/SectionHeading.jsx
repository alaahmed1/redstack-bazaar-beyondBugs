import { Group, Text } from '@mantine/core'

export function SectionHeading({ eyebrow, title, action }) {
  return (
    <Group justify="space-between" align="flex-end" mb="md" mt={40} wrap="wrap">
      <div>
        {eyebrow && <Text className="bb-eyebrow bb-page-eyebrow">( {eyebrow} )</Text>}
        <h2 className="bb-display" style={{ fontSize: 'var(--text-section)', margin: 0 }}>{title}</h2>
      </div>
      {action}
    </Group>
  )
}

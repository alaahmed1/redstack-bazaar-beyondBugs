import { useEffect } from 'react'
import { Group, Text } from '@mantine/core'

const SITE = 'Beyond Bazaar'

export function PageHeader({ eyebrow, title, actions }) {
  // Keep the tab title in step with the page, so screen readers announce each navigation.
  useEffect(() => {
    document.title = `${title} - ${SITE}`
    return () => { document.title = SITE }
  }, [title])

  return (
    <Group justify="space-between" align="flex-end" mb="md" wrap="wrap">
      <div>
        {eyebrow && <Text className="bb-eyebrow bb-page-eyebrow">( {eyebrow} )</Text>}
        <h1 className="bb-display" style={{ fontSize: 'var(--text-title)', margin: 0, color: 'var(--text-primary)' }}>{title}</h1>
      </div>
      {actions && <Group gap="xs" className="bb-on-page">{actions}</Group>}
    </Group>
  )
}

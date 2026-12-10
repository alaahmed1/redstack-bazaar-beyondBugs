import { Button, Text } from '@mantine/core'
import { Link } from 'react-router-dom'

function Panel({ title, text, actionLabel }) {
  return (
    <div data-reveal className="bb-card" style={{ maxWidth: 480, margin: '64px auto', textAlign: 'center' }}>
      <h1 className="bb-display" style={{ fontSize: 'var(--text-title)', margin: 0 }}>{title}</h1>
      <Text c="dimmed" my="sm">{text}</Text>
      <Button component={Link} to="/catalog">{actionLabel}</Button>
    </div>
  )
}

export const NoAccessPage = () => <Panel title="No access" text="Your account cannot open this page." actionLabel="Back to catalog" />
export const NotFoundPage = () => <Panel title="Not found" text="This page does not exist." actionLabel="Back to catalog" />

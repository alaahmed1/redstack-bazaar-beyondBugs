import { Alert, Button, Loader, Skeleton, Stack, Text } from '@mantine/core'
import { IconAlertCircle, IconInbox } from '@tabler/icons-react'
import { Link } from 'react-router-dom'

export function LoadingState({ label = 'Loading' }) {
  return (
    <Stack align="center" py={48} role="status" aria-live="polite">
      <Loader color="bb" size="sm" />
      <Text size="sm" className="bb-page-note">{label}...</Text>
    </Stack>
  )
}

export function CardSkeleton({ count = 8 }) {
  return (
    <div className="bb-grid-products">
      <span role="status" className="bb-sr">Loading</span>
      {Array.from({ length: count }, (_, i) => <Skeleton key={i} height={300} radius={10} aria-hidden="true" />)}
    </div>
  )
}

export function ErrorState({ error, onRetry, title = 'Something went wrong' }) {
  return (
    <Alert role="alert" icon={<IconAlertCircle size={18} />} color="red" radius="lg" title={title}>
      <Text size="sm">{error?.message ?? 'The request could not be completed.'}</Text>
      {onRetry && <Button mt="sm" size="xs" variant="default" onClick={onRetry}>Try again</Button>}
    </Alert>
  )
}

export function EmptyState({ title, description, actionLabel, actionTo }) {
  return (
    <div data-reveal className="bb-card" style={{ maxWidth: 520, margin: '32px auto', textAlign: 'center' }}>
      <div className="bb-emptyicon" aria-hidden="true"><IconInbox size={32} stroke={1.25} /></div>
      <Text className="bb-heading">{title}</Text>
      {description && <Text size="sm" c="dimmed" mt={6}>{description}</Text>}
      {actionTo && <Button component={Link} to={actionTo} mt="lg">{actionLabel}</Button>}
    </div>
  )
}

export function UnavailableState({ title, children }) {
  return (
    <div data-reveal className="bb-card" style={{ border: '1px dashed var(--border-default)' }}>
      <Text className="bb-heading">{title}</Text>
      <Text size="sm" c="dimmed" mt={4}>{children}</Text>
    </div>
  )
}

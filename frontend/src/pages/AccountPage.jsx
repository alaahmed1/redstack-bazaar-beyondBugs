import { startTransition } from 'react'
import { Badge, Button, Text } from '@mantine/core'
import { useNavigate } from 'react-router-dom'
import { PageHeader } from '../components/PageHeader'
import { useAuth } from '../features/auth/useAuth'

export function AccountPage() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const rows = [
    ['Email', user.email],
    ['Role', user.role],
    user.vendorStatus && ['Vendor status', user.vendorStatus],
  ].filter(Boolean)

  return (
    <>
      <PageHeader eyebrow="account" title="My account" />
      <div data-reveal className="bb-card" style={{ maxWidth: 560 }}>
        {rows.map(([label, value]) => (
          <div key={label} style={{ display: 'flex', justifyContent: 'space-between', padding: '12px 0', borderBottom: '1px solid var(--border-default)' }}>
            <Text size="sm" c="dimmed">{label}</Text>
            {label === 'Vendor status' ? <Badge variant="light">{value}</Badge> : <Text size="sm" fw={500}>{value}</Text>}
          </div>
        ))}
        <Button variant="default" mt="lg" onClick={() => startTransition(() => { logout(); navigate('/') })}>Sign out</Button>
      </div>
    </>
  )
}

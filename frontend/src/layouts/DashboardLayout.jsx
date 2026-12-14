import { startTransition, useRef, useState } from 'react'
import { Burger, Button, Drawer, Text } from '@mantine/core'
import { NavLink, useNavigate } from 'react-router-dom'
import { AppFooter } from '../components/AppFooter'
import { Logo } from '../components/Logo'
import { RouteView } from '../components/RouteView'
import { useScrollReveal } from '../hooks/useScrollReveal'
import { useAuth } from '../features/auth/useAuth'
import { nameFromEmail } from '../utils/format'

const NAV = {
  VENDOR: [
    { to: '/vendor', label: 'Dashboard', end: true },
    { to: '/vendor/products', label: 'Products' },
    { to: '/vendor/orders', label: 'Orders' },
    { to: '/catalog', label: 'Storefront' },
  ],
  STAFF: [
    { to: '/staff/orders', label: 'Orders' },
    { to: '/staff/scanner', label: 'Scanner' },
    { to: '/catalog', label: 'Storefront' },
  ],
  ADMIN: [
    { to: '/admin', label: 'Dashboard', end: true },
    { to: '/admin/reports', label: 'Reports' },
    { to: '/admin/vendors', label: 'Vendors' },
    { to: '/admin/users', label: 'Users' },
    { to: '/admin/products', label: 'Products' },
    { to: '/admin/orders', label: 'Orders' },
    { to: '/admin/scanner', label: 'Scanner' },
    { to: '/catalog', label: 'Storefront' },
  ],
}

const ROLE_LABEL = { VENDOR: 'Vendor', STAFF: 'Staff', ADMIN: 'Admin' }

function SideContent({ user, onNavigate, onSignOut }) {
  const items = NAV[user.role] ?? []
  return (
    <>
      <Logo sub={ROLE_LABEL[user.role]} />
      <nav aria-label="Section" style={{ marginTop: 24, display: 'grid', gap: 4 }}>
        {[...items, { to: '/decode', label: 'Barcode decoder' }].map((item) => (
          <NavLink key={item.to} to={item.to} end={item.end} onClick={onNavigate}
            className={({ isActive }) => `bb-sidelink${isActive ? ' active' : ''}`}>
            {item.label}
          </NavLink>
        ))}
      </nav>
      <div style={{ marginTop: 'auto', paddingTop: 24 }}>
        <Text size="sm" fw={500}>{nameFromEmail(user.email)}</Text>
        <Text size="xs" c="dimmed" mb="sm" style={{ overflowWrap: 'anywhere' }}>{user.email}</Text>
        <Button variant="default" fullWidth onClick={onSignOut}>Sign out</Button>
      </div>
    </>
  )
}

export function DashboardLayout() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const shellRef = useRef(null)
  useScrollReveal(shellRef)
  // Same transition as the router, so the role guard never sees "signed out" on the protected URL.
  const signOut = () => startTransition(() => { logout(); navigate('/') })

  return (
    <div className="bb-shell" ref={shellRef}>
      <a href="#main" className="bb-skip">Skip to content</a>
      <aside className="bb-sidebar bb-card" aria-label="Sidebar">
        <SideContent user={user} onSignOut={signOut} />
      </aside>
      <div>
        <div className="bb-mobile-bar">
          <Logo sub={ROLE_LABEL[user.role]} />
          <Burger opened={open} onClick={() => setOpen((o) => !o)} aria-label="Toggle navigation" />
        </div>
        <Drawer opened={open} onClose={() => setOpen(false)} size="xs" padding="lg" title="Menu">
          <div style={{ display: 'flex', flexDirection: 'column', minHeight: '80vh' }}>
            <SideContent user={user} onNavigate={() => setOpen(false)} onSignOut={signOut} />
          </div>
        </Drawer>
        <RouteView style={{ marginTop: 8 }} />
        <AppFooter />
      </div>
    </div>
  )
}

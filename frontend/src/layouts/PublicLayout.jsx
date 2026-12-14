import { startTransition, useRef, useState } from 'react'
import { Alert, Burger, Button, Drawer, Group, Menu } from '@mantine/core'
import { IconChevronDown, IconLogout, IconShoppingBag, IconUser } from '@tabler/icons-react'
import { Link, NavLink, useNavigate } from 'react-router-dom'
import { AppFooter } from '../components/AppFooter'
import { Logo } from '../components/Logo'
import { RouteView } from '../components/RouteView'
import { useBump } from '../hooks/useBump'
import { useScrollReveal } from '../hooks/useScrollReveal'
import { useAuth } from '../features/auth/useAuth'
import { homeFor } from '../features/auth/roles'
import { useCart } from '../features/cart/useCart'

export function PublicLayout() {
  const { user, logout, sessionExpired, dismissSessionExpired } = useAuth()
  const { count } = useCart()
  const navigate = useNavigate()
  const [drawer, setDrawer] = useState(false)
  const pageRef = useRef(null)
  useScrollReveal(pageRef)
  const bump = useBump(count)
  const link = ({ isActive }) => `bb-navlink${isActive ? ' active' : ''}`

  return (
    <div className="bb-page" ref={pageRef}>
      <a href="#main" className="bb-skip">Skip to content</a>
      <header className="bb-topbar">
        <Logo />
        <nav aria-label="Main">
          <NavLink to="/catalog" className={link}>Catalog</NavLink>
          <NavLink to="/decode" className={link}>Barcode decoder</NavLink>
          {user?.role === 'CUSTOMER' && <NavLink to="/orders" className={link}>Orders</NavLink>}
          {user && user.role !== 'CUSTOMER' && <NavLink to={homeFor(user)} className={link}>Dashboard</NavLink>}
        </nav>
        <Group gap="xs" wrap="nowrap">
          <Burger className="bb-burger" size="sm" opened={drawer} onClick={() => setDrawer((o) => !o)} aria-label="Toggle navigation" />
          <Button component={Link} to="/cart" variant="default" size="sm" leftSection={<IconShoppingBag size={16} />} aria-label={`Cart, ${count} items`}><span key={bump} className={bump ? 'bb-bump' : undefined}>{count}</span></Button>
          {user ? (
            <Menu position="bottom-end" width={220}>
              <Menu.Target>
                <Button size="sm" rightSection={<IconChevronDown size={14} />} aria-label="Account menu"><span className="bb-hide-sm">Account</span><IconUser className="bb-show-sm" size={16} /></Button>
              </Menu.Target>
              <Menu.Dropdown>
                <Menu.Label style={{ overflowWrap: 'anywhere', whiteSpace: 'normal' }}>{user.email}</Menu.Label>
                <Menu.Item leftSection={<IconUser size={14} />} onClick={() => navigate('/account')}>My account</Menu.Item>
                <Menu.Item leftSection={<IconLogout size={14} />} onClick={() => startTransition(() => { logout(); navigate('/') })}>Sign out</Menu.Item>
              </Menu.Dropdown>
            </Menu>
          ) : (
            <Button component={Link} to="/login" size="sm">Sign in</Button>
          )}
        </Group>
      </header>
      <Drawer opened={drawer} onClose={() => setDrawer(false)} size="xs" padding="lg" title="Menu">
        <nav aria-label="Main mobile" style={{ display: 'grid', gap: 4 }}>
          <NavLink to="/catalog" className="bb-sidelink" onClick={() => setDrawer(false)}>Catalog</NavLink>
          <NavLink to="/decode" className="bb-sidelink" onClick={() => setDrawer(false)}>Barcode decoder</NavLink>
          {user?.role === 'CUSTOMER' && <NavLink to="/orders" className="bb-sidelink" onClick={() => setDrawer(false)}>Orders</NavLink>}
          {user && user.role !== 'CUSTOMER' && <NavLink to={homeFor(user)} className="bb-sidelink" onClick={() => setDrawer(false)}>Dashboard</NavLink>}
          {user && <NavLink to="/account" className="bb-sidelink" onClick={() => setDrawer(false)}>My account</NavLink>}
          {!user && <NavLink to="/register" className="bb-sidelink" onClick={() => setDrawer(false)}>Create account</NavLink>}
        </nav>
      </Drawer>
      {sessionExpired && (
        <Alert mt="sm" color="yellow" radius="lg" withCloseButton onClose={dismissSessionExpired} title="Signed out">
          Your session is no longer valid. Please sign in again.
        </Alert>
      )}
      <RouteView style={{ marginTop: 24 }} />
      <AppFooter />
    </div>
  )
}

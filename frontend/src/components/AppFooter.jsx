import { Link } from 'react-router-dom'
import { useAuth } from '../features/auth/useAuth'
import { CATEGORIES, CATEGORY_LABELS } from '../utils/categories'

export function AppFooter() {
  const { user } = useAuth()
  return (
    <footer className="bb-footer" data-reveal>
      <p className="bb-display bb-footer__brand">Beyond Bazaar</p>
      <nav aria-label="Shop">
        <p className="bb-mono">Shop</p>
        <Link to="/catalog">All products</Link>
        {CATEGORIES.map((c) => <Link key={c} to={`/catalog?category=${c}#products`}>{CATEGORY_LABELS[c]}</Link>)}
      </nav>
      <nav aria-label="Account">
        <p className="bb-mono">Account</p>
        <Link to="/cart">Cart</Link>
        {user ? <Link to="/account">My account</Link> : <><Link to="/login">Sign in</Link><Link to="/register">Register</Link></>}
        {user?.role === 'CUSTOMER' && <Link to="/orders">My orders</Link>}
      </nav>
      <p className="bb-footer__legal">Beyond Bazaar by BeyondBugs</p>
    </footer>
  )
}

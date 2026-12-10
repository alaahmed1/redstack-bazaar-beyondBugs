import { useEffect } from 'react'
import { Button, Text } from '@mantine/core'
import { IconChevronRight } from '@tabler/icons-react'
import { Link, useLocation } from 'react-router-dom'
import { CategoryCards } from '../components/CategoryCard'
import { AuthPanel } from '../features/auth/AuthPanel'
import { useAuth } from '../features/auth/useAuth'
import { homeFor } from '../features/auth/roles'
import { FeaturedProducts } from '../features/products/FeaturedProducts'
import { ProductCollection } from '../features/products/ProductCollection'
import { CATEGORIES } from '../utils/categories'
import { nameFromEmail } from '../utils/format'

const CHEVRON = <IconChevronRight size={14} />
const AUTH_PATHS = ['/login', '/register']

function SignedInCard({ user }) {
  return (
    <section className="bb-card">
      <h2 className="bb-display" style={{ fontSize: 'var(--text-section)', margin: '0 0 8px' }}>Hello, {nameFromEmail(user.email)}</h2>
      <Text size="sm" c="dimmed" mb="md">You are signed in as {user.role.toLowerCase()}.</Text>
      <Button component={Link} to={homeFor(user)} fullWidth>Continue</Button>
    </section>
  )
}

// /login and /register: an editorial photo beside the form.
function AccountEntry({ initialMode }) {
  const { user, status } = useAuth()
  return (
    <div className="bb-home">
      <div className="bb-photo bb-home__photo">
        <img src="/assets/photos/editorial-wear.webp" alt="" width="1200" height="801" decoding="async" />
        <div className="bb-photo__scrim" />
        <div className="bb-photo__copy">
          <p className="bb-mono">Beyond Bazaar</p>
          <h1 className="bb-display bb-photo__title">One place to shop, sell and manage.</h1>
        </div>
      </div>
      <div style={{ minWidth: 0 }}>
        {status === 'loading' ? null : user ? <SignedInCard user={user} /> : <AuthPanel initialMode={initialMode} />}
      </div>
    </div>
  )
}

function Landing() {
  const { user } = useAuth()
  return (
    <>
      <section className="bb-photo bb-bleed bb-bleed--top bb-hero-full" aria-labelledby="home-title">
        <img src="/assets/photos/editorial-hero.webp" alt="" width="1920" height="1281" fetchPriority="high" />
        <div className="bb-photo__scrim" />
        <div className="bb-photo__copy bb-enter">
          <p className="bb-mono">Beyond Bazaar marketplace</p>
          <h1 id="home-title" className="bb-display bb-photo__title">Everyday things, from vendors we have approved.</h1>
          <div><Button component={Link} to="/catalog" className="bb-btn-light" rightSection={CHEVRON}>Shop now</Button></div>
        </div>
      </section>

      <section className="bb-bleed bb-strip" aria-labelledby="strip-title">
        <div className="bb-strip__inner" data-reveal>
          <p className="bb-mono">How it works</p>
          <div>
            <h2 id="strip-title" className="bb-display bb-strip__title">One marketplace for shoppers, vendors and the team behind it.</h2>
            <Text size="sm" c="dimmed" mt="xs" maw={480}>Customers browse and order. Vendors list products after approval. Every price is in OMR.</Text>
            <Button component={Link} to={user ? homeFor(user) : '/register'} mt="lg" rightSection={CHEVRON}>
              {user ? 'Continue' : 'Create an account'}
            </Button>
          </div>
        </div>
      </section>

      <section className="bb-section" aria-labelledby="cat-title">
        <h2 id="cat-title" className="bb-display bb-section__title" data-reveal>Shop by category</h2>
        <CategoryCards categories={CATEGORIES} />
      </section>

      <FeaturedProducts title="Make it yours." sort="stock,desc" />

      <section className="bb-photo bb-bleed bb-campaign" aria-labelledby="campaign-title">
        <img src="/assets/photos/editorial-campaign.webp" alt="" width="1920" height="1280" loading="lazy" decoding="async" />
        <div className="bb-photo__scrim bb-photo__scrim--side" />
        <h2 id="campaign-title" className="bb-display bb-campaign__title" data-reveal>Room to sit back. Furniture for every corner.</h2>
        <Button component={Link} to="/catalog?category=FURNITURE#products" className="bb-btn-light bb-campaign__cta" rightSection={CHEVRON}>
          Browse furniture
        </Button>
      </section>

      <div className="bb-section">
        <ProductCollection eyebrow="collection" title="Lowest prices" sort="price,asc" />
      </div>

      {!user && (
        <section className="bb-promo" aria-label="For vendors" data-reveal>
          <div className="bb-promo__panel bb-promo__panel--yellow">
            <p className="bb-mono">For vendors</p>
            <h2 className="bb-display bb-promo__title">Sell on Beyond Bazaar.</h2>
            <Text size="sm" maw={380}>Register as a vendor. An admin reviews every account before products go live.</Text>
            <div><Button component={Link} to="/register" rightSection={CHEVRON}>Register as a vendor</Button></div>
          </div>
          <div className="bb-promo__panel bb-promo__panel--surface">
            <p className="bb-mono">Already with us</p>
            <h2 className="bb-display bb-promo__title">Pick up where you left off.</h2>
            <Text size="sm" maw={380}>Track orders, download invoices and manage your shop.</Text>
            <div><Button component={Link} to="/login" variant="default" rightSection={CHEVRON}>Sign in</Button></div>
          </div>
        </section>
      )}
    </>
  )
}

export function HomePage({ initialMode = 'login' }) {
  const { pathname } = useLocation()

  useEffect(() => { document.title = 'Beyond Bazaar' }, [])

  return AUTH_PATHS.includes(pathname) ? <AccountEntry initialMode={initialMode} /> : <Landing />
}

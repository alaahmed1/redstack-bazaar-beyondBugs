import { IconChevronRight } from '@tabler/icons-react'
import { Link } from 'react-router-dom'
import { Money } from '../../components/Money'
import { ProductTile } from '../../components/ProductTile'
import { CardSkeleton, ErrorState } from '../../components/States'
import { useProducts } from './queries'

const COUNT = 3

// Three real products in a staggered editorial layout.
export function FeaturedProducts({ title, sort }) {
  const { data, isPending, error, refetch } = useProducts({ page: 0, size: COUNT, sort })
  // The staggered layout has exactly COUNT slots.
  const products = (data?.content ?? []).slice(0, COUNT)
  if (!isPending && !error && products.length === 0) return null

  return (
    <section className="bb-section" aria-label="Featured products">
      <h2 className="bb-display bb-section__title bb-section__title--left" data-reveal>{title}</h2>
      {error ? <ErrorState error={error} onRetry={refetch} title="Could not load products" />
        : isPending ? <CardSkeleton count={COUNT} />
        : (
          <div className="bb-stagger">
            {products.map((p) => (
              <Link key={p.id} to={`/products/${p.id}`} className="bb-feature" data-reveal>
                <ProductTile category={p.category} label={p.name} />
                <span className="bb-feature__label">
                  <span className="bb-tilelabel"><span>{p.name}</span><IconChevronRight size={14} aria-hidden="true" /></span>
                  <Money value={p.price} size={15} />
                </span>
              </Link>
            ))}
          </div>
        )}
    </section>
  )
}

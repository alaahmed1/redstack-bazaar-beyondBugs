import { Button } from '@mantine/core'
import { Link } from 'react-router-dom'
import { CardSkeleton, ErrorState } from '../../components/States'
import { SectionHeading } from '../../components/SectionHeading'
import { ProductCard } from './ProductCard'
import { useProducts } from './queries'

// A short row of real products from the API, sorted server-side (the API sorts by name, price or stock).
export function ProductCollection({ eyebrow, title, sort, size = 4 }) {
  const { data, isPending, error, refetch } = useProducts({ page: 0, size, sort })
  const products = data?.content ?? []
  if (!isPending && !error && products.length === 0) return null
  return (
    <section aria-label={title}>
      <SectionHeading eyebrow={eyebrow} title={title}
        action={<Button component={Link} to={`/catalog?sort=${encodeURIComponent(sort)}#products`} variant="default" size="sm">See all</Button>} />
      {error ? <ErrorState error={error} onRetry={refetch} title="Could not load products" />
        : isPending ? <CardSkeleton count={size} />
        : <div className="bb-collection">{products.map((p) => <ProductCard key={p.id} product={p} />)}</div>}
    </section>
  )
}

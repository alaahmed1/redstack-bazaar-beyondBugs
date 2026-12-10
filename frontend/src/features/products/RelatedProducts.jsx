import { SectionHeading } from '../../components/SectionHeading'
import { ProductCard } from './ProductCard'
import { useProducts } from './queries'

const SHOWN = 4

// Other products in the same backend category. Optional content: if the request fails or
// returns nothing else, the section is left out and the product page is unaffected.
export function RelatedProducts({ category, excludeId }) {
  const { data } = useProducts({ page: 0, size: SHOWN + 1, category })
  const related = (data?.content ?? []).filter((p) => p.id !== excludeId).slice(0, SHOWN)
  if (related.length === 0) return null
  return (
    <section aria-label="Related products" className="bb-section">
      <SectionHeading eyebrow="same category" title="You may also like" />
      <div className="bb-collection">{related.map((p) => <ProductCard key={p.id} product={p} />)}</div>
    </section>
  )
}

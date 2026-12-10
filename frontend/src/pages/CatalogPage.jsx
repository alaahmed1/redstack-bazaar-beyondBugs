import { useState } from 'react'
import { Group, NumberInput, Pagination, Select, TextInput } from '@mantine/core'
import { useDebouncedValue } from '@mantine/hooks'
import { IconSearch } from '@tabler/icons-react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { CardSkeleton, EmptyState, ErrorState } from '../components/States'
import { PageHeader } from '../components/PageHeader'
import { FilterPills } from '../components/FilterPills'
import { ProductCard } from '../features/products/ProductCard'
import { useProducts } from '../features/products/queries'
import { CATEGORIES, CATEGORY_LABELS } from '../utils/categories'

const PAGE_SIZE = 12
const SORTS = [
  { value: '', label: 'Sort: Default' },
  { value: 'name,asc', label: 'Name A-Z' },
  { value: 'price,asc', label: 'Price: low to high' },
  { value: 'price,desc', label: 'Price: high to low' },
  { value: 'stock,desc', label: 'Most stock' },
]

// Keyed by navigation so a category link clicked while already on /catalog re-applies its filter.
export function CatalogPage() {
  const { key } = useLocation()
  return <Catalog key={key} />
}

function Catalog() {
  // Category and sort can arrive from a link (home page category cards, "See all").
  const [searchParams] = useSearchParams()
  const linkedCategory = searchParams.get('category')
  const linkedSort = searchParams.get('sort')
  const [category, setCategory] = useState(CATEGORIES.includes(linkedCategory) ? linkedCategory : '')
  const [search, setSearch] = useState('')
  const [minPrice, setMinPrice] = useState('')
  const [maxPrice, setMaxPrice] = useState('')
  const [sort, setSort] = useState(SORTS.some((s) => s.value === linkedSort) ? linkedSort : '')
  const [page, setPage] = useState(1)
  const [q] = useDebouncedValue(search.trim(), 350)
  const [min] = useDebouncedValue(minPrice, 500)
  const [max] = useDebouncedValue(maxPrice, 500)

  const params = {
    page: page - 1, size: PAGE_SIZE,
    ...(category && { category }),
    ...(q && { q }),
    ...(min !== '' && { minPrice: min }),
    ...(max !== '' && { maxPrice: max }),
    ...(sort && { sort }),
  }
  const { data, isPending, isFetching, error, refetch } = useProducts(params)

  const change = (setter) => (value) => { setter(value); setPage(1) }
  const products = data?.content ?? []

  return (
    <>
      <PageHeader
        eyebrow={data ? `${data.totalElements} products` : 'catalog'}
        title="Catalog"
        actions={[
          <TextInput key="s" className="bb-search" aria-label="Search products" placeholder="Search products" radius="xl" w={{ base: '100%', sm: 260 }}
            leftSection={<IconSearch size={16} />} value={search} onChange={(e) => change(setSearch)(e.currentTarget.value)} />,
          <Select key="o" aria-label="Sort products" data={SORTS} value={sort} allowDeselect={false} radius="xl" w={190}
            onChange={(v) => change(setSort)(v ?? '')} />,
        ]}
      />
      <Group gap="xs" mt="lg" mb="xl" p="sm" align="center" id="products" className="bb-filterbar" style={{ scrollMarginTop: 96 }}>
        <FilterPills label="Filter by category" value={category} onChange={change(setCategory)}
          options={[{ value: '', label: 'All' }, ...CATEGORIES.map((c) => ({ value: c, label: CATEGORY_LABELS[c] }))]} />
        <NumberInput aria-label="Minimum price" placeholder="Min OMR" min={0} decimalScale={3} hideControls w={110} size="xs"
          value={minPrice} onChange={change(setMinPrice)} />
        <NumberInput aria-label="Maximum price" placeholder="Max OMR" min={0} decimalScale={3} hideControls w={110} size="xs"
          value={maxPrice} onChange={change(setMaxPrice)} />
      </Group>

      {error && !data ? <ErrorState error={error} onRetry={refetch} title="Could not load products" />
        : isPending ? <CardSkeleton />
        : products.length === 0 ? (
          <EmptyState title="No products found" description="Try a different search, category or price range." />
        ) : (
          <div style={{ opacity: isFetching ? 0.6 : 1, transition: 'opacity 120ms' }}>
            <div className="bb-grid-products">
              {products.map((p) => <ProductCard key={p.id} product={p} />)}
            </div>
            {data.totalPages > 1 && (
              <Group justify="center" mt="xl">
                <Pagination total={data.totalPages} value={page} onChange={setPage} color="bb"
                  getControlProps={(control) => ({ 'aria-label': `${control} page` })} />
              </Group>
            )}
          </div>
        )}
    </>
  )
}

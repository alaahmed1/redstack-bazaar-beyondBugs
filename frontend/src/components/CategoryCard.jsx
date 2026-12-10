import { IconChevronRight } from '@tabler/icons-react'
import { Link } from 'react-router-dom'
import { CATEGORY_LABELS, CATEGORY_PHOTO } from '../utils/categories'

// Photo tile with an underlined label below; opens the catalog filtered to one backend category.
export function CategoryCard({ category }) {
  const label = CATEGORY_LABELS[category]
  return (
    <Link to={`/catalog?category=${category}#products`} className="bb-catcard" data-reveal aria-label={`Shop ${label}`}>
      <span className="bb-catcard__media">
        <img src={CATEGORY_PHOTO[category]} alt="" width="640" height="480" loading="lazy" decoding="async" />
      </span>
      <span className="bb-tilelabel">
        <span>{label}</span>
        <IconChevronRight size={14} aria-hidden="true" />
      </span>
    </Link>
  )
}

export function CategoryCards({ categories }) {
  return <div className="bb-catgrid">{categories.map((c) => <CategoryCard key={c} category={c} />)}</div>
}

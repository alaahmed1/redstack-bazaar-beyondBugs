import { IconPhotoOff } from '@tabler/icons-react'
import { CATEGORY_PHOTO } from '../utils/categories'

// Demo only: the backend has no product image field, so the seeded demo products get a stock photo
// matched by name (credits in public/assets/photos/products/CREDITS.md). Any other product shows its
// category photo, and unknown categories get a neutral icon.
const DEMO_PHOTOS = new Set([
  'cotton-t-shirt', 'denim-jacket', 'summer-dress', 'wool-scarf', 'running-shorts',
  'wireless-earbuds', 'smart-watch', 'bluetooth-speaker', 'laptop-stand', 'usb-c-hub',
  'oak-desk', 'study-chair', 'bookshelf', 'coffee-table', 'bedside-cabinet',
  'building-blocks', 'puzzle-set', 'remote-car', 'plush-bear', 'science-kit',
])

function productPhoto(name, category) {
  const slug = name?.replace(/^demo /i, '').trim().toLowerCase().replace(/\s+/g, '-')
  return DEMO_PHOTOS.has(slug) ? `/assets/photos/products/${slug}.webp` : CATEGORY_PHOTO[category]
}

// Without a height the tile is square and fills its column.
export function ProductTile({ category, height, label }) {
  const photo = productPhoto(label, category)
  return (
    <div
      role="img"
      aria-label={photo ? `${label ?? 'Product'} (illustrative photo)` : 'No image available'}
      className="bb-tile"
      style={{ ...(height ? { height } : { aspectRatio: '1 / 1' }), overflow: 'hidden', gridTemplate: '100% / 100%' }}
    >
      {photo
        ? <img src={photo} alt="" loading="lazy" decoding="async" style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
        : <IconPhotoOff size={56} stroke={1} aria-hidden="true" />}
    </div>
  )
}

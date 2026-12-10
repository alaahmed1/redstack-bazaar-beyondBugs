import { IconPhotoOff } from '@tabler/icons-react'
import { CATEGORY_ICON } from '../utils/categoryIcons'

// Neutral placeholder: the backend has no product image field, so every product shows a quiet
// category icon, labelled "no image" rather than imitating a photograph.
// Without a height the tile is square and fills its column.
export function ProductTile({ category, height, label }) {
  const Icon = CATEGORY_ICON[category] ?? IconPhotoOff
  return (
    <div
      role="img"
      aria-label={label ? `${label} (no image available)` : 'No image available'}
      className="bb-tile"
      style={height ? { height } : { aspectRatio: '1 / 1' }}
    >
      <Icon size={height ? Math.max(24, Math.round(height * 0.3)) : 56} stroke={1} aria-hidden="true" />
    </div>
  )
}

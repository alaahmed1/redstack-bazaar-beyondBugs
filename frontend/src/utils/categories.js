export const CATEGORIES = ['CLOTHES', 'ELECTRONICS', 'FURNITURE', 'TOYS']

export const CATEGORY_LABELS = {
  CLOTHES: 'Clothes',
  ELECTRONICS: 'Electronics',
  FURNITURE: 'Furniture',
  TOYS: 'Toys',
}

// Editorial photography for category cards and banners (see docs/ASSETS.md). These are category images,
// never product photos: the backend has no product image field.
export const CATEGORY_PHOTO = {
  CLOTHES: '/assets/photos/clothes.webp',
  ELECTRONICS: '/assets/photos/electronics.webp',
  FURNITURE: '/assets/photos/furniture.webp',
  TOYS: '/assets/photos/toys.webp',
}

export const CLOTHING_SIZES = ['XS', 'S', 'M', 'L', 'XL', 'XXL']

export const LOW_STOCK_THRESHOLD = 5 // matches AdminReportService.LOW_STOCK_THRESHOLD
export const MAX_QUANTITY_PER_PRODUCT = 10000 // matches OrderService

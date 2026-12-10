// The API cannot list a vendor's products, so IDs of products created in this tab are
// remembered here. They are only IDs the server returned to this vendor.
const key = (userId) => `bb.vendor-products:${userId}`

export function createdProductIds(userId) {
  try {
    const parsed = JSON.parse(sessionStorage.getItem(key(userId)) ?? '[]')
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

export function rememberCreatedProduct(userId, productId) {
  sessionStorage.setItem(key(userId), JSON.stringify([...new Set([...createdProductIds(userId), productId])]))
}

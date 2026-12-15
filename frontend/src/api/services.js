import { api } from './client'

const data = (response) => response.data

export const authApi = {
  me: (authorization) => api.get('/me', {
    headers: authorization ? { Authorization: `Basic ${authorization}` } : undefined,
    skipUnauthorizedHandler: true,
  }).then(data),
  signup: (body) => api.post('/auth/signup', body).then(data),
}

export const productsApi = {
  list: (params) => api.get('/products', { params }).then(data),
  // The signed-in vendor's own products.
  mine: () => api.get('/products/mine').then(data),
  get: (id) => api.get(`/products/${id}`).then(data),
  create: (body) => api.post('/products', body).then(data),
  update: (id, body) => api.put(`/products/${id}`, body).then(data),
  remove: (id) => api.delete(`/products/${id}`).then(data),
}

export const ordersApi = {
  checkout: (items) => api.post('/orders', { items }).then(data),
  mine: () => api.get('/orders').then(data),
  vendorLines: () => api.get('/orders/vendor').then(data),
  get: (id) => api.get(`/orders/${id}`).then(data),
  invoice: (id) => api.get(`/orders/${id}/invoice`).then(data),
  updateStatus: (id, status) => api.patch(`/orders/${id}/status`, { status }).then(data),
  // The customer's own order, before it ships.
  cancel: (id) => api.post(`/orders/${id}/cancel`).then(data),
}

export const invoicesApi = {
  get: (number) => api.get(`/invoices/${encodeURIComponent(number)}`).then(data),
  file: (number) => api.get(`/invoices/${encodeURIComponent(number)}/file`, {
    responseType: 'blob',
  }).then(data),
}

export const scansApi = {
  decode: (input) => api.get('/scanner/decode', { params: { input } }).then(data),
  // Decodes a delivery receipt and adds the units to the product's stock.
  create: (productId, sequence) => api.post('/inventory/scans', { productId, sequence }).then(data),
  list: () => api.get('/inventory/scans').then(data),
  get: (id) => api.get(`/inventory/scans/${id}`).then(data),
  // Admin only: stock moves by the difference from the recorded count.
  correct: (id, correctedUnits) => api.patch(`/inventory/scans/${id}`, { correctedUnits }).then(data),
  // Admin only: deletes the whole history and leaves stock as it is.
  clear: () => api.delete('/inventory/scans').then(data),
}

export const adminApi = {
  users: () => api.get('/admin/users').then(data),
  setUserRole: (userId, role) => api.patch(`/admin/users/${userId}/role`, { role }).then(data),
  vendors: () => api.get('/admin/vendors').then(data),
  // `vendorId` is the vendor profile ID; status is APPROVED or BLOCKED.
  setVendorStatus: (vendorId, status) => api.patch(`/admin/vendors/${vendorId}/status`, { status }).then(data),
}

export const reportsApi = {
  topProducts: () => api.get('/admin/reports/top-products').then(data),
  vendorRevenue: () => api.get('/admin/reports/revenue/vendors').then(data),
  categoryRevenue: () => api.get('/admin/reports/revenue/categories').then(data),
  lowStock: () => api.get('/admin/reports/low-stock').then(data),
}

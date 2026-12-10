import { z } from 'zod'
import { CATEGORIES, CLOTHING_SIZES } from '../../utils/categories'

const number = z.union([z.number(), z.string()]).transform((v) => (v === '' || v == null ? undefined : Number(v)))

// Mirrors ProductRequest + the per-category rules in ProductService.
export function buildProductSchema({ isEdit, isAdmin }) {
  return z.object({
    name: z.string().trim().min(1, 'Name is required').max(255, 'At most 255 characters'),
    description: z.string().max(255, 'At most 255 characters').optional(),
    category: z.enum(CATEGORIES, { error: 'Choose a category' }),
    price: number.refine((v) => v != null && v > 0, 'Price must be greater than 0'),
    stock: number.optional(),
    size: z.string().optional(),
    warrantyMonths: number.optional(),
    material: z.string().max(255, 'At most 255 characters').optional(),
    minAge: number.optional(),
    vendorId: z.string().optional(),
  }).superRefine((v, ctx) => {
    const add = (path, message) => ctx.addIssue({ code: 'custom', path: [path], message })
    if (!isEdit && (v.stock == null || !Number.isInteger(v.stock) || v.stock < 0)) add('stock', 'Stock must be a whole number, 0 or more')
    if (v.category === 'CLOTHES' && !CLOTHING_SIZES.includes(v.size)) add('size', 'Choose a size')
    if (v.category === 'ELECTRONICS' && (v.warrantyMonths == null || !Number.isInteger(v.warrantyMonths) || v.warrantyMonths < 1)) add('warrantyMonths', 'Warranty must be at least 1 month')
    if (v.category === 'FURNITURE' && !v.material?.trim()) add('material', 'Material is required')
    if (v.category === 'TOYS' && (v.minAge == null || !Number.isInteger(v.minAge) || v.minAge < 0 || v.minAge > 18)) add('minAge', 'Age must be between 0 and 18')
    if (isAdmin && !isEdit && !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(v.vendorId ?? '')) add('vendorId', 'Enter the vendor ID (UUID)')
  })
}

export const EMPTY_PRODUCT = {
  name: '', description: '', category: 'CLOTHES', price: '', stock: '', size: '', warrantyMonths: '', material: '', minAge: '', vendorId: '',
}

// Only send the fields that belong to the chosen category.
export function toRequestBody(v, { isEdit, isAdmin }) {
  return {
    name: v.name,
    description: v.description?.trim() || null,
    category: v.category,
    price: v.price,
    size: v.category === 'CLOTHES' ? v.size : null,
    warrantyMonths: v.category === 'ELECTRONICS' ? v.warrantyMonths : null,
    material: v.category === 'FURNITURE' ? v.material.trim() : null,
    minAge: v.category === 'TOYS' ? v.minAge : null,
    ...(!isEdit && { stock: v.stock }),
    ...(isAdmin && !isEdit && { vendorId: v.vendorId }),
  }
}

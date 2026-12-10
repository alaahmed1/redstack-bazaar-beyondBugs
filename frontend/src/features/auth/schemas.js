import { z } from 'zod'

export const loginSchema = z.object({
  email: z.email('Enter a valid email address'),
  password: z.string().min(1, 'Password is required'),
})

// Mirrors SignupRequest: email <= 254, password >= 8, shopName <= 150 (vendors only).
export const signupSchema = z.object({
  email: z.email('Enter a valid email address').max(254, 'Email must be at most 254 characters'),
  password: z.string().min(8, 'Password must be at least 8 characters'),
  accountType: z.enum(['CUSTOMER', 'VENDOR']),
  shopName: z.string().max(150, 'Shop name must be at most 150 characters').optional(),
}).superRefine((value, ctx) => {
  if (value.accountType === 'VENDOR' && !value.shopName?.trim()) {
    ctx.addIssue({ code: 'custom', path: ['shopName'], message: 'Shop name is required for vendor accounts' })
  }
})

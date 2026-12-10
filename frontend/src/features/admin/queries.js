import { useQuery } from '@tanstack/react-query'
import { reportsApi } from '../../api/services'

export const useTopProducts = () => useQuery({ queryKey: ['reports', 'top'], queryFn: reportsApi.topProducts })
export const useVendorRevenue = () => useQuery({ queryKey: ['reports', 'vendors'], queryFn: reportsApi.vendorRevenue })
export const useCategoryRevenue = () => useQuery({ queryKey: ['reports', 'categories'], queryFn: reportsApi.categoryRevenue })
export const useLowStock = () => useQuery({ queryKey: ['reports', 'low-stock'], queryFn: reportsApi.lowStock })

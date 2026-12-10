import { useQuery } from '@tanstack/react-query'
import { ordersApi } from '../../api/services'

export const useMyOrders = () => useQuery({ queryKey: ['orders', 'mine'], queryFn: ordersApi.mine })
export const useOrder = (id) => useQuery({ queryKey: ['order', id], queryFn: () => ordersApi.get(id), enabled: Boolean(id) })
export const useOrderInvoice = (id) => useQuery({ queryKey: ['order', id, 'invoice'], queryFn: () => ordersApi.invoice(id), enabled: Boolean(id) })
export const useVendorLines = () => useQuery({ queryKey: ['orders', 'vendor'], queryFn: ordersApi.vendorLines })

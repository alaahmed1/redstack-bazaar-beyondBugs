import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { productsApi } from '../../api/services'

export const useProducts = (params) => useQuery({
  queryKey: ['products', params],
  queryFn: () => productsApi.list(params),
  placeholderData: keepPreviousData,
})

export const useProduct = (id, options = {}) => useQuery({
  queryKey: ['product', id],
  queryFn: () => productsApi.get(id),
  enabled: Boolean(id),
  ...options,
})

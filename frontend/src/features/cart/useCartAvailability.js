import { useEffect } from 'react'
import { useQueries } from '@tanstack/react-query'
import { productsApi } from '../../api/services'
import { lineIssue } from './cartLines'
import { useCart } from './useCart'

// Defined once so React Query can keep the combined result stable between renders.
const combine = (results) => results.map((r) => ({ product: r.data ?? null, isGone: r.error?.status === 404 }))

// Checks the cart against current price and stock, so problems show before checkout.
export function useCartAvailability() {
  const { lines, refreshProducts } = useCart()
  // One entry per cart line, in the same order.
  const checks = useQueries({
    queries: lines.map((l) => ({
      queryKey: ['product', l.productId],
      queryFn: () => productsApi.get(l.productId),
      staleTime: 0,
    })),
    combine,
  })

  useEffect(() => {
    refreshProducts(checks.flatMap((c) => (c.product ? [c.product] : [])))
  }, [checks, refreshProducts])

  const gone = new Set(lines.filter((_, i) => checks[i]?.isGone).map((l) => l.productId))
  const isUnavailable = (productId) => gone.has(productId)
  return {
    isUnavailable,
    hasIssues: lines.some((l) => lineIssue(l, isUnavailable(l.productId))),
  }
}

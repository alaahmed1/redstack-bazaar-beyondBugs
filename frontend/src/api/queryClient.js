import { QueryClient } from '@tanstack/react-query'

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      refetchOnWindowFocus: false,
      // Do not retry client errors (401/403/404/400); retry transient ones once.
      retry: (count, error) => (error?.status >= 500 || error?.code === 'NETWORK') && count < 1,
    },
  },
})

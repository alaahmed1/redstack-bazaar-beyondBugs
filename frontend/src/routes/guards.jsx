import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { ErrorState, LoadingState } from '../components/States'
import { useAuth } from '../features/auth/useAuth'

// Frontend guards are a convenience only: the backend enforces every rule.
export function RequireRole({ roles }) {
  const { user, status } = useAuth()
  const location = useLocation()

  if (status === 'loading') return <LoadingState label="Checking your session" />
  if (status === 'error') {
    return <ErrorState title="Could not restore your session" error={{ message: 'The server could not be reached. You are still signed in on this device.' }}
      onRetry={() => window.location.reload()} />
  }
  if (!user) return <Navigate to="/login" replace state={{ from: `${location.pathname}${location.search}${location.hash}` }} />
  if (roles && !roles.includes(user.role)) return <Navigate to="/no-access" replace />
  return <Outlet />
}

import { useCallback, useEffect, useMemo, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { authApi } from '../../api/services'
import { setUnauthorizedHandler } from '../../api/client'
import { adoptGuestCart, removeCart } from '../cart/cartStorage'
import { AuthContext } from './authContext'
import { clearToken, encodeBasic, getToken, setToken } from './authStorage'

export function AuthProvider({ children }) {
  const queryClient = useQueryClient()
  const [user, setUser] = useState(null)
  const [status, setStatus] = useState(getToken() ? 'loading' : 'anonymous')
  const [sessionExpired, setSessionExpired] = useState(false)

  const endSession = useCallback(() => {
    clearToken()
    setUser(null)
    setStatus('anonymous')
    queryClient.clear()
  }, [queryClient])

  // Signing out also removes the account's cart. An expired session keeps it, so the
  // same customer finds it again after signing back in.
  const logout = useCallback(() => {
    if (user) removeCart(user.id)
    endSession()
  }, [user, endSession])

  // Restore a session that survived a page refresh.
  useEffect(() => {
    const token = getToken()
    if (!token) return undefined
    let cancelled = false
    authApi.me(token)
      .then((me) => {
        if (cancelled) return
        // Anything added while the session was loading went to the guest cart.
        if (me.role === 'CUSTOMER') adoptGuestCart(me.id)
        setUser(me)
        setStatus('authenticated')
      })
      .catch((e) => {
        if (cancelled) return
        // Only a rejected session is cleared. A network blip or 5xx keeps the token so a refresh can restore it.
        const rejected = e.status === 401 || e.status === 403
        if (rejected) clearToken()
        // 'error' lets protected routes show the failure instead of a bare sign-in form.
        setStatus(rejected ? 'anonymous' : 'error')
      })
    return () => { cancelled = true }
  }, [])

  // Any 401 on a protected call ends the session.
  useEffect(() => {
    setUnauthorizedHandler(() => {
      setSessionExpired(true)
      endSession()
    })
    return () => setUnauthorizedHandler(null)
  }, [endSession])

  const login = useCallback(async (email, password) => {
    const token = encodeBasic(email, password)
    const me = await authApi.me(token) // throws ApiError on bad credentials
    setToken(token)
    if (me.role === 'CUSTOMER') adoptGuestCart(me.id)
    setUser(me)
    setStatus('authenticated')
    setSessionExpired(false)
    queryClient.clear()
    return me
  }, [queryClient])

  const refreshUser = useCallback(async () => {
    const me = await authApi.me(getToken())
    setUser(me)
    return me
  }, [])

  const value = useMemo(() => ({
    user, status, sessionExpired, login, logout, refreshUser,
    dismissSessionExpired: () => setSessionExpired(false),
  }), [user, status, sessionExpired, login, logout, refreshUser])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

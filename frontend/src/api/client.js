import axios from 'axios'
import { clearToken, getToken } from '../features/auth/authStorage'

export class ApiError extends Error {
  constructor(message, { status = 0, code = 'ERROR' } = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

let onUnauthorized = null
export const setUnauthorizedHandler = (handler) => { onUnauthorized = handler }

export const api = axios.create({
  baseURL: '/api',
  headers: { Accept: 'application/json' },
  timeout: 15000,
})

api.interceptors.request.use((config) => {
  const token = getToken()
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Basic ${token}`
  }
  return config
})

// Only the backend's own message is surfaced: never the request config or headers.
function toApiError(error) {
  if (!error.response) {
    const offline = error.code === 'ECONNABORTED'
      ? 'The server took too long to respond.'
      : 'Cannot reach the server. Check that the backend is running.'
    return new ApiError(offline, { code: 'NETWORK' })
  }
  const { status, data } = error.response
  const message = (data && typeof data === 'object' && data.message)
    || (status === 403 ? 'You do not have permission to do that.' : null)
    || (status === 401 ? 'Valid credentials are required.' : null)
    || 'The request could not be completed.'
  const code = (data && data.code) || 'HTTP_ERROR'
  return new ApiError(message, { status, code })
}

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const apiError = toApiError(error)
    if (apiError.status === 401 && getToken() && !error.config?.skipUnauthorizedHandler) {
      clearToken()
      onUnauthorized?.()
    }
    return Promise.reject(apiError)
  },
)

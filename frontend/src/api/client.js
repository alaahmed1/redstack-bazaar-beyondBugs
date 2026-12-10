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

// Used when the response carries no message, such as Spring's default error body.
const FALLBACK_MESSAGES = {
  400: 'The request was not valid. Check the values and try again.',
  401: 'Valid credentials are required.',
  403: 'You do not have permission to do that.',
  404: 'The requested item was not found.',
  409: 'This conflicts with a recent change. Refresh and try again.',
  422: 'The request was not valid. Check the values and try again.',
}
const SERVER_ERROR_MESSAGE = 'The server had a problem. Please try again.'

// File downloads ask for a Blob, so their JSON error body arrives as a Blob too.
async function readBody(data) {
  if (!(data instanceof Blob)) return data
  try {
    return JSON.parse(await data.text())
  } catch {
    return null
  }
}

// Only the backend's own message is surfaced: never the request config or headers.
async function toApiError(error) {
  if (!error.response) {
    const offline = error.code === 'ECONNABORTED'
      ? 'The server took too long to respond.'
      : 'Cannot reach the server. Check that the backend is running.'
    return new ApiError(offline, { code: 'NETWORK' })
  }
  const { status } = error.response
  const body = await readBody(error.response.data)
  const message = body?.message
    || FALLBACK_MESSAGES[status]
    || (status >= 500 ? SERVER_ERROR_MESSAGE : 'The request could not be completed.')
  return new ApiError(message, { status, code: body?.code || 'HTTP_ERROR' })
}

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const apiError = await toApiError(error)
    if (apiError.status === 401 && getToken() && !error.config?.skipUnauthorizedHandler) {
      clearToken()
      onUnauthorized?.()
    }
    return Promise.reject(apiError)
  },
)

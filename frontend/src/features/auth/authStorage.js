// Basic auth needs the credentials on every request. They are kept as an encoded
// token in sessionStorage only (cleared on logout, tab close or any 401).
// This is encoding, not encryption: it is a limit of HTTP Basic, not a safe vault.
const KEY = 'bb.session'

export function encodeBasic(email, password) {
  const bytes = new TextEncoder().encode(`${email}:${password}`)
  let binary = ''
  bytes.forEach((b) => { binary += String.fromCharCode(b) })
  return btoa(binary)
}

export const getToken = () => sessionStorage.getItem(KEY)
export const setToken = (token) => sessionStorage.setItem(KEY, token)
export const clearToken = () => sessionStorage.removeItem(KEY)

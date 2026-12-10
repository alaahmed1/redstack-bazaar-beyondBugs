export function formatDate(value) {
  if (!value) return '-'
  return new Date(value).toLocaleDateString('en-GB', {
    day: '2-digit', month: 'short', year: 'numeric',
  })
}

export function shortId(id) {
  return id ? String(id).slice(0, 8).toUpperCase() : ''
}

export function nameFromEmail(email) {
  if (!email) return ''
  const local = email.split('@')[0].replace(/[._-]+/g, ' ')
  return local.charAt(0).toUpperCase() + local.slice(1)
}

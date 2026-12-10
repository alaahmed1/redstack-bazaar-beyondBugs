export const HOME_BY_ROLE = {
  CUSTOMER: '/catalog',
  VENDOR: '/vendor',
  STAFF: '/staff/orders',
  ADMIN: '/admin',
}

export const homeFor = (user) => HOME_BY_ROLE[user?.role] ?? '/'

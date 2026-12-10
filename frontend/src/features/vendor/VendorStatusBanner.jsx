import { Alert } from '@mantine/core'
import { IconAlertTriangle, IconCircleCheck, IconClock } from '@tabler/icons-react'

const BANNERS = {
  PENDING: { color: 'yellow', icon: IconClock, title: 'Awaiting admin approval', text: 'You cannot add or change products until an admin approves your shop.' },
  BLOCKED: { color: 'red', icon: IconAlertTriangle, title: 'Your vendor account is blocked', text: 'You cannot add or change products. Contact an administrator.' },
  APPROVED: { color: 'green', icon: IconCircleCheck, title: 'Approved vendor', text: 'You can list and manage your products.' },
}

export function VendorStatusBanner({ status }) {
  const banner = BANNERS[status]
  if (!banner) return null
  const Icon = banner.icon
  return <Alert color={banner.color} radius="lg" icon={<Icon size={18} />} title={banner.title} mb="md" role="status">{banner.text}</Alert>
}

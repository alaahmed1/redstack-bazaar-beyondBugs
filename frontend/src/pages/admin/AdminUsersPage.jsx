import { useState } from 'react'
import { Alert, Button, Select, Stack, Text } from '@mantine/core'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { adminApi } from '../../api/services'
import { PageHeader } from '../../components/PageHeader'
import { ErrorState, LoadingState } from '../../components/States'
import { useAuth } from '../../features/auth/useAuth'

const ROLES = ['ADMIN', 'STAFF', 'VENDOR', 'CUSTOMER']

export function AdminUsersPage() {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const users = useQuery({ queryKey: ['admin', 'users'], queryFn: adminApi.users })
  const [userId, setUserId] = useState(null)
  const [role, setRole] = useState(null)
  const change = useMutation({
    mutationFn: ({ id, role: next }) => adminApi.setUserRole(id, next),
    // Leaving the VENDOR role blocks the vendor profile, so the vendor list changes too.
    onSuccess: () => {
      for (const key of ['users', 'vendors']) queryClient.invalidateQueries({ queryKey: ['admin', key] })
    },
  })

  // You cannot change your own role (the backend rejects it too), so leave yourself out.
  const options = (users.data ?? [])
    .filter((u) => u.email.toLowerCase() !== user.email.toLowerCase())
    .map((u) => ({ value: u.id, label: `${u.email} (${u.role})` }))
  const ready = userId !== null && role !== null

  const submit = (event) => {
    event.preventDefault()
    if (ready && !change.isPending) change.mutate({ id: userId, role })
  }

  return (
    <>
      <PageHeader eyebrow="admin" title="Users" />
      <div data-reveal className="bb-card" style={{ maxWidth: 520 }}>
        <Text size="sm" c="dimmed" mb="sm">Change the role of another account. You cannot change your own.</Text>
        {users.isPending ? <LoadingState label="Loading users" />
          : users.error ? <ErrorState error={users.error} onRetry={users.refetch} />
          : (
            <form onSubmit={submit}>
              <Stack gap="sm">
                <Select label="User" placeholder="Search by email" data={options} required searchable
                  nothingFoundMessage="No matching users" value={userId}
                  onChange={(next) => { setUserId(next); change.reset() }} />
                <Select label="New role" placeholder="Choose a role" data={ROLES} required value={role}
                  onChange={(next) => { setRole(next); change.reset() }} />
                <Button type="submit" loading={change.isPending} disabled={!ready}>Save role</Button>
              </Stack>
            </form>
          )}
        {change.error && <Alert mt="sm" color="red" radius="md" role="alert" title="Role not changed">{change.error.message}</Alert>}
        {change.data && <Alert mt="sm" color="green" radius="md" role="status">{change.data.email} is now {change.data.role}.</Alert>}
      </div>
    </>
  )
}

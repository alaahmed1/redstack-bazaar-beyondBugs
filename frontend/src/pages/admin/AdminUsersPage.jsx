import { useState } from 'react'
import { Alert, Button, Select, Stack, Text, TextInput } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { adminApi } from '../../api/services'
import { PageHeader } from '../../components/PageHeader'

const ROLES = ['ADMIN', 'STAFF', 'VENDOR', 'CUSTOMER']
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

export function AdminUsersPage() {
  const queryClient = useQueryClient()
  const [userId, setUserId] = useState('')
  const [role, setRole] = useState(null)
  const change = useMutation({
    mutationFn: ({ id, role: next }) => adminApi.setUserRole(id, next),
    // Leaving the VENDOR role blocks the vendor profile, so the vendor list changes too.
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'vendors'] }),
  })

  const id = userId.trim()
  const badId = id !== '' && !UUID.test(id)
  const ready = UUID.test(id) && role !== null

  const submit = (event) => {
    event.preventDefault()
    if (ready && !change.isPending) change.mutate({ id, role })
  }

  return (
    <>
      <PageHeader eyebrow="admin" title="Users" />
      <div data-reveal className="bb-card" style={{ maxWidth: 520 }}>
        <Text size="sm" c="dimmed" mb="sm">Change the role of an account. Enter the user account ID, not the vendor ID.</Text>
        <form onSubmit={submit}>
          <Stack gap="sm">
            <TextInput label="User account ID" placeholder="xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx" required
              value={userId} error={badId ? 'Enter a valid user ID (UUID).' : null}
              onChange={(e) => { setUserId(e.currentTarget.value); change.reset() }} />
            <Select label="New role" placeholder="Choose a role" data={ROLES} required value={role}
              onChange={(next) => { setRole(next); change.reset() }} />
            <Button type="submit" loading={change.isPending} disabled={!ready}>Save role</Button>
          </Stack>
        </form>
        {change.error && <Alert mt="sm" color="red" radius="md" role="alert" title="Role not changed">{change.error.message}</Alert>}
        {change.data && <Alert mt="sm" color="green" radius="md" role="status">{change.data.email} is now {change.data.role}.</Alert>}
      </div>
    </>
  )
}

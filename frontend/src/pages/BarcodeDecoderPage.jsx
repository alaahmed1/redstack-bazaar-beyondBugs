import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { Alert, Button, Code, Group, Stack, Text, TextInput } from '@mantine/core'
import { scansApi } from '../api/services'
import { PageHeader } from '../components/PageHeader'

export function BarcodeDecoderPage() {
  const [sequence, setSequence] = useState('')
  const decoder = useMutation({ mutationFn: scansApi.decode })

  return (
    <>
      <PageHeader title="Barcode decoder" />
      <div className="bb-card" style={{ maxWidth: 640 }}>
        <form onSubmit={(event) => {
          event.preventDefault()
          if (!decoder.isPending) decoder.mutate(sequence)
        }}>
          <Stack gap="md">
            <TextInput
              label="Barcode sequence"
              description="Enter a sequence to see the units in each box."
              placeholder="For example abbcc"
              value={sequence}
              disabled={decoder.isPending}
              onChange={(event) => { setSequence(event.currentTarget.value); decoder.reset() }}
            />
            <Group>
              <Button type="submit" loading={decoder.isPending}>Decode</Button>
            </Group>
            {decoder.isError && <Alert color="red" title="Could not decode sequence" role="alert">{decoder.error.message}</Alert>}
            {decoder.isSuccess && (
              <Alert color="green" title="Units per box" role="status">
                <Code>[{decoder.data.join(', ')}]</Code>
                <Text size="sm" mt="xs">Total units: {decoder.data.reduce((sum, units) => sum + units, 0)}</Text>
              </Alert>
            )}
          </Stack>
        </form>
      </div>
    </>
  )
}

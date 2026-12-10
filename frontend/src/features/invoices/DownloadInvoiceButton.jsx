import { useState } from 'react'
import { Button, Text } from '@mantine/core'
import { IconDownload } from '@tabler/icons-react'
import { invoicesApi } from '../../api/services'
import { saveBlob } from '../../utils/download'

export function DownloadInvoiceButton({ invoiceNumber, variant = 'filled', size }) {
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)

  const download = async () => {
    setLoading(true)
    setError(null)
    try {
      saveBlob(await invoicesApi.file(invoiceNumber), `${invoiceNumber}.txt`)
    } catch (e) {
      setError(e.status === 404 ? 'The invoice file is not available on the server.' : e.message)
    } finally {
      setLoading(false)
    }
  }

  return (
    <>
      <Button variant={variant} size={size} loading={loading} leftSection={<IconDownload size={16} />} onClick={download}>
        Download invoice
      </Button>
      {error && <Text size="xs" c="red" role="alert" mt={4}>{error}</Text>}
    </>
  )
}

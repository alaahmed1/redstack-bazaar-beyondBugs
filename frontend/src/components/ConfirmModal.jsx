import { Button, Group, Modal, Text } from '@mantine/core'

export function ConfirmModal({ opened, title, message, confirmLabel = 'Confirm', dismissLabel = 'Cancel', loading, error, onConfirm, onClose }) {
  return (
    <Modal opened={opened} onClose={onClose} title={title} centered radius="lg">
      <Text size="sm">{message}</Text>
      {error && <Text size="sm" c="red" mt="sm" role="alert">{error}</Text>}
      <Group justify="flex-end" mt="lg">
        <Button variant="default" onClick={onClose} disabled={loading}>{dismissLabel}</Button>
        <Button color="red" onClick={onConfirm} loading={loading}>{confirmLabel}</Button>
      </Group>
    </Modal>
  )
}

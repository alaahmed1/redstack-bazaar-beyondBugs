import { useEffect, useRef, useState } from 'react'
import { Alert, Button, Group, Text } from '@mantine/core'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconAlertCircle, IconArrowLeft, IconArrowRight, IconInfoCircle } from '@tabler/icons-react'
import { Link, useNavigate } from 'react-router-dom'
import { ordersApi } from '../api/services'
import { CheckoutSteps } from '../components/CheckoutSteps'
import { EmptyState } from '../components/States'
import { Money } from '../components/Money'
import { PageHeader } from '../components/PageHeader'
import { ProductTile } from '../components/ProductTile'
import { useCart } from '../features/cart/useCart'

const STEP_REVIEW = 0
const STEP_PAYMENT = 1

function CartLine({ line }) {
  return (
    <div className="bb-line">
      <div className="bb-line__thumb"><ProductTile category={line.category} height={56} label={line.name} /></div>
      <div className="bb-line__main">
        <Text size="sm" fw={500} lineClamp={2}>{line.name}</Text>
        <Text size="xs" c="dimmed">Quantity {line.quantity}</Text>
      </div>
      <Money value={Number(line.price) * line.quantity} size={15} strong />
    </div>
  )
}

export function CheckoutPage() {
  const { lines, subtotal, clear } = useCart()
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [step, setStep] = useState(STEP_REVIEW)
  const headingRef = useRef(null)
  const focusedStep = useRef(step)

  // Move focus to the step heading when the step changes, so keyboard and screen-reader users follow along.
  // Comparing steps (not a first-render flag) stays correct when StrictMode runs the effect twice.
  useEffect(() => {
    if (focusedStep.current === step) return
    focusedStep.current = step
    headingRef.current?.focus()
  }, [step])

  const placeOrder = useMutation({
    mutationFn: () => ordersApi.checkout(lines.map((l) => ({ productId: l.productId, quantity: l.quantity }))),
    onSuccess: (order) => {
      clear()
      queryClient.invalidateQueries({ queryKey: ['orders'] })
      queryClient.invalidateQueries({ queryKey: ['products'] })
      queryClient.invalidateQueries({ queryKey: ['product'] })
      navigate(`/orders/${order.orderId}/confirmation`, { replace: true })
    },
    // A timeout can still mean the server created the order: refresh the list so My orders shows the truth.
    onError: (error) => {
      if (error.code === 'NETWORK') queryClient.invalidateQueries({ queryKey: ['orders'] })
      // Out of stock (409) or deleted (404): the cached catalog is out of date.
      if (error.status === 409 || error.status === 404) {
        queryClient.invalidateQueries({ queryKey: ['products'] })
        queryClient.invalidateQueries({ queryKey: ['product'] })
      }
    },
  })

  if (lines.length === 0 && !placeOrder.isSuccess) {
    return <EmptyState title="Nothing to check out" description="Your cart is empty." actionLabel="Browse catalog" actionTo="/catalog" />
  }

  return (
    <>
      <PageHeader title="Checkout" />
      <CheckoutSteps current={step} />
      <div className="bb-two-col">
        <div style={{ alignSelf: 'start' }}>
          <div key={step} className="bb-card bb-step-panel">
            {step === STEP_REVIEW ? (
              <>
                <Text className="bb-heading" mb="xs" tabIndex={-1} ref={headingRef} component="h2" style={{ margin: 0 }}>Review items</Text>
                {lines.map((l) => <CartLine key={l.productId} line={l} />)}
                <Group justify="space-between" mt="md">
                  <Button component={Link} to="/cart" variant="default" leftSection={<IconArrowLeft size={16} />}>Edit cart</Button>
                  <Button rightSection={<IconArrowRight size={16} />} onClick={() => setStep(STEP_PAYMENT)}>Continue to payment</Button>
                </Group>
              </>
            ) : (
              <>
                <Text className="bb-heading" mb="xs" tabIndex={-1} ref={headingRef} component="h2" style={{ margin: 0 }}>Payment</Text>
                <Alert icon={<IconInfoCircle size={18} />} className="bb-alert-info" radius="lg" title="No online payment yet" mt="sm">
                  This store does not take payment online. Placing the order reserves your stock and creates an invoice.
                  No card or delivery details are collected, and nothing is charged.
                </Alert>
                {placeOrder.error && (
                  <Alert mt="md" color="red" radius="lg" icon={<IconAlertCircle size={16} />} role="alert" title="Order not placed">
                    {placeOrder.error.message}{placeOrder.error.code === 'NETWORK' && ' Check My orders before trying again: the order may already have been placed.'}
                  </Alert>
                )}
                <Group justify="space-between" mt="lg">
                  <Button variant="default" leftSection={<IconArrowLeft size={16} />} disabled={placeOrder.isPending} onClick={() => setStep(STEP_REVIEW)}>Back</Button>
                  <Button loading={placeOrder.isPending} onClick={() => placeOrder.mutate()}>Place order</Button>
                </Group>
              </>
            )}
          </div>
        </div>
        <aside data-reveal className="bb-card bb-glossy" style={{ alignSelf: 'start' }} aria-label="Order summary">
          <Text className="bb-heading" mb="xs" component="h2" style={{ margin: 0 }}>Order summary</Text>
          {lines.map((l) => (
            <Group key={l.productId} justify="space-between" py={6} wrap="nowrap" align="flex-start">
              <Text size="sm" style={{ minWidth: 0 }}>{l.name} <Text span c="dimmed">x {l.quantity}</Text></Text>
              <Money value={Number(l.price) * l.quantity} size={14} />
            </Group>
          ))}
          <Group justify="space-between" mt="sm" pt="sm" style={{ borderTop: '1px solid var(--border-default)' }}>
            <Text size="sm" fw={500}>Items subtotal</Text>
            <Money value={subtotal} size={18} strong />
          </Group>
          <Text size="xs" c="dimmed" mt="xs">Fees and VAT are added by the server. The final total appears on your invoice.</Text>
        </aside>
      </div>
    </>
  )
}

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
import { CartLineItem } from '../features/cart/CartLineItem'
import { OrderTotals } from '../features/cart/OrderTotals'
import { lineSubtotal } from '../features/cart/pricing'
import { useCart } from '../features/cart/useCart'
import { useCartAvailability } from '../features/cart/useCartAvailability'

const STEP_REVIEW = 0
const STEP_PAYMENT = 1

export function CheckoutPage() {
  const { lines, totals, clear } = useCart()
  const { isUnavailable, hasIssues } = useCartAvailability()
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
                {lines.map((l) => (
                  <div key={l.productId} className="bb-line" style={{ display: 'block' }}>
                    <CartLineItem line={l} unavailable={isUnavailable(l.productId)} />
                  </div>
                ))}
                {hasIssues && <Text size="sm" c="red" mt="sm">Fix or remove the marked items to continue.</Text>}
                <Group justify="space-between" mt="md">
                  <Button component={Link} to="/cart" variant="default" leftSection={<IconArrowLeft size={16} />}>Edit cart</Button>
                  <Button rightSection={<IconArrowRight size={16} />} disabled={hasIssues} onClick={() => setStep(STEP_PAYMENT)}>Continue to payment</Button>
                </Group>
              </>
            ) : (
              <>
                <Text className="bb-heading" mb="xs" tabIndex={-1} ref={headingRef} component="h2" style={{ margin: 0 }}>Payment</Text>
                <Alert icon={<IconInfoCircle size={18} />} className="bb-alert-info" radius="lg" title="No online payment yet" mt="sm">
                  This store does not take payment online. Placing the order reserves your stock and creates an invoice.
                  No card or delivery details are collected, and nothing is charged.
                </Alert>
                {hasIssues && <Text size="sm" c="red" mt="sm">An item is no longer available in this quantity. Go back to fix your order.</Text>}
                {placeOrder.error && (
                  <Alert mt="md" color="red" radius="lg" icon={<IconAlertCircle size={16} />} role="alert" title="Order not placed">
                    {placeOrder.error.message}{placeOrder.error.code === 'NETWORK' && ' Check My orders before trying again: the order may already have been placed.'}
                  </Alert>
                )}
                <Group justify="space-between" mt="lg">
                  <Button variant="default" leftSection={<IconArrowLeft size={16} />} disabled={placeOrder.isPending} onClick={() => setStep(STEP_REVIEW)}>Back</Button>
                  <Button loading={placeOrder.isPending} disabled={hasIssues} onClick={() => placeOrder.mutate()}>Place order</Button>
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
              <Money value={lineSubtotal(l)} size={14} />
            </Group>
          ))}
          <div style={{ borderTop: '1px solid var(--border-default)', marginTop: 8, paddingTop: 8 }}>
            <OrderTotals totals={totals} />
          </div>
        </aside>
      </div>
    </>
  )
}

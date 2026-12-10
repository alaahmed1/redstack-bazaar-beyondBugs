import { IconCheck } from '@tabler/icons-react'

const STEPS = ['Checkout', 'Payment', 'Confirmation']

// Progress indicator for the three checkout stages. `current` is 0-based; 3 means all complete.
export function CheckoutSteps({ current }) {
  return (
    <ol className="bb-steps bb-glass" aria-label="Checkout progress">
      {STEPS.map((label, i) => {
        const state = i < current ? 'done' : i === current ? 'current' : 'todo'
        return (
          <li key={label} className={`bb-steps__item bb-steps__item--${state}`} aria-current={state === 'current' ? 'step' : undefined}>
            <span className="bb-steps__dot">{state === 'done' ? <IconCheck size={14} aria-hidden="true" /> : i + 1}</span>
            <span className="bb-steps__label">{label}</span>
            <span className="bb-sr">{state === 'done' ? ' (completed)' : state === 'current' ? ' (current step)' : ''}</span>
          </li>
        )
      })}
    </ol>
  )
}

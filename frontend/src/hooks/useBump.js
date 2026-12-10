import { useState } from 'react'

// Returns a counter that increments whenever `value` changes (0 on first render).
// Use it as a `key` to replay a short feedback animation, e.g. the cart count.
export function useBump(value) {
  const [last, setLast] = useState(value)
  const [tick, setTick] = useState(0)
  if (last !== value) {
    setLast(value)
    setTick((t) => t + 1)
  }
  return tick
}

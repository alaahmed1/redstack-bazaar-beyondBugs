import { useEffect } from 'react'

// Scroll-triggered reveals driven by one IntersectionObserver per layout.
// Any element marked `data-reveal` fades in and rises once, the first time it
// enters the viewport. The hook sets `data-in` (an attribute React does not manage)
// and a short transition-delay so cards that enter together stagger in DOM order.
// New nodes (route changes, loaded data) are picked up by a MutationObserver.
const STEP_MS = 45
const MAX_STEPS = 7
const DELAY_CLEAR_MS = 900

export function useScrollReveal(rootRef) {
  useEffect(() => {
    const root = rootRef.current
    if (!root) return undefined

    if (typeof IntersectionObserver === 'undefined') {
      root.querySelectorAll('[data-reveal]').forEach((el) => el.setAttribute('data-in', ''))
      return undefined
    }

    const timers = new Set()
    const io = new IntersectionObserver((entries) => {
      let order = 0
      for (const entry of entries) {
        if (!entry.isIntersecting) continue
        const el = entry.target
        io.unobserve(el)
        el.style.transitionDelay = `${Math.min(order, MAX_STEPS) * STEP_MS}ms`
        order += 1
        el.setAttribute('data-in', '')
        // Clear the delay afterwards so later hover or state transitions are not delayed.
        const timer = setTimeout(() => { el.style.transitionDelay = ''; timers.delete(timer) }, DELAY_CLEAR_MS)
        timers.add(timer)
      }
    // Threshold 0: a ratio threshold can never be met by an element many viewports tall.
    }, { rootMargin: '0px 0px -6% 0px', threshold: 0 })

    const watch = (node) => {
      if (node.nodeType !== Node.ELEMENT_NODE) return
      if (node.hasAttribute('data-reveal') && !node.hasAttribute('data-in')) io.observe(node)
      node.querySelectorAll('[data-reveal]:not([data-in])').forEach((el) => io.observe(el))
    }

    watch(root)
    const mutations = new MutationObserver((records) => {
      records.forEach((record) => record.addedNodes.forEach(watch))
    })
    mutations.observe(root, { childList: true, subtree: true })

    return () => {
      io.disconnect()
      mutations.disconnect()
      timers.forEach(clearTimeout)
    }
  }, [rootRef])
}

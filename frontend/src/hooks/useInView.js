import { useEffect, useRef, useState } from 'react'

const DEFAULT_OPTIONS = { rootMargin: '0px 0px -8% 0px' }

// One-shot visibility flag: becomes true the first time the element is on screen and stays true.
// Used to mount charts only when they scroll into view so their entrance animation is seen.
export function useInView(options = DEFAULT_OPTIONS) {
  const ref = useRef(null)
  const [inView, setInView] = useState(() => typeof IntersectionObserver === 'undefined')

  useEffect(() => {
    const el = ref.current
    if (!el || inView) return undefined
    const io = new IntersectionObserver(([entry]) => {
      if (entry.isIntersecting) { setInView(true); io.disconnect() }
    }, options)
    io.observe(el)
    return () => io.disconnect()
  }, [inView, options])

  return [ref, inView]
}

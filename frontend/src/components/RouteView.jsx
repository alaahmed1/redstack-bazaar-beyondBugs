import { Suspense, useEffect, useRef } from 'react'
import { Outlet, useLocation, useNavigationType } from 'react-router-dom'
import { RouteErrorBoundary } from './RouteErrorBoundary'
import { LoadingState } from './States'

// <main> region for a layout. On navigation it fades the new page in (opacity only, 180ms),
// returns scroll to the top and moves focus to the region so keyboard and screen-reader users
// start at the new content. Navigation itself is never delayed: there is no exit animation.
export function RouteView({ style }) {
  const { pathname } = useLocation()
  const navigationType = useNavigationType()
  const mainRef = useRef(null)
  const lastPath = useRef(pathname)

  useEffect(() => {
    if (lastPath.current === pathname) return
    lastPath.current = pathname
    // Back and Forward keep the browser's own scroll position.
    if (navigationType !== 'POP') window.scrollTo(0, 0)
    mainRef.current?.focus({ preventScroll: true })
  }, [pathname, navigationType])

  return (
    <main id="main" ref={mainRef} tabIndex={-1} className="bb-main" style={style}>
      <div key={pathname} className="bb-route">
        {/* Suspense here keeps the navigation on screen while a page's code loads. */}
        <RouteErrorBoundary>
          <Suspense fallback={<LoadingState />}><Outlet /></Suspense>
        </RouteErrorBoundary>
      </div>
    </main>
  )
}

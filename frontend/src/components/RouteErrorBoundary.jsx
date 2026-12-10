import { Component } from 'react'
import { Button } from '@mantine/core'
import { ErrorState } from './States'

// Keeps one broken page from blanking the whole app. RouteView re-mounts it on every navigation,
// so moving to another page clears the error.
export class RouteErrorBoundary extends Component {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <div>
        <ErrorState title="This page could not be displayed" error={{ message: 'An unexpected error occurred while drawing this page.' }} />
        <Button mt="md" onClick={() => window.location.reload()}>Reload page</Button>
      </div>
    )
  }
}

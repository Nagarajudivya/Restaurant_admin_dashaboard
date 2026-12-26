import { Component } from 'react'
import Button from './ui/Button.jsx'

/**
 * Without this, a failed page download or a crash while drawing leaves a blank screen.
 * It must be a class: React has no hook for catching errors in child components.
 */
export default class ErrorBoundary extends Component {
  state = { failed: false }

  static getDerivedStateFromError() {
    return { failed: true }
  }

  render() {
    if (!this.state.failed) return this.props.children
    return (
      <main role="alert" className="grid min-h-dvh place-content-center justify-items-center gap-4 px-4 text-center">
        <h1 className="text-xl font-semibold">This page could not be shown</h1>
        <p className="text-ink-700">Check your internet connection, then load it again.</p>
        <Button onClick={() => window.location.reload()}>Load again</Button>
      </main>
    )
  }
}

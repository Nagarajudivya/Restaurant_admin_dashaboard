import { useCallback, useEffect, useRef, useState } from 'react'
import { parseApiError } from '../utils/apiError.js'

/**
 * Loads data again every few seconds. Each wait starts after the previous answer, so slow answers
 * never pile up. A failed refresh keeps the old data and sets stale. isFinished(data) ends it.
 */
export function usePolling(load, deps, { interval = 5000, whenHidden = false, isFinished = () => false } = {}) {
  const [state, setState] = useState({ data: null, error: null })
  const refreshRef = useRef(null)

  useEffect(() => {
    let timer
    let controller
    let finished = false

    async function refresh() {
      clearTimeout(timer)
      controller?.abort() // an older answer must not replace a newer one
      const { signal } = (controller = new AbortController())
      try {
        const data = await load(signal)
        if (signal.aborted) return
        setState({ data, error: null })
        finished = isFinished(data)
      } catch (e) {
        if (signal.aborted) return
        setState((old) => ({ ...old, error: parseApiError(e).message }))
        const status = e.response?.status
        finished = status >= 400 && status < 500 && status !== 429 // asking again would not help
      }
      if (!finished && (whenHidden || !document.hidden)) timer = setTimeout(refresh, interval)
    }

    // Phones suspend hidden pages, so catch up as soon as the page is visible again.
    const onVisible = () => {
      if (!document.hidden && !finished) refresh()
    }
    refreshRef.current = refresh
    refresh()
    document.addEventListener('visibilitychange', onVisible)
    return () => {
      clearTimeout(timer)
      controller?.abort()
      document.removeEventListener('visibilitychange', onVisible)
    }
    // The caller lists what load depends on.
  }, deps)

  const reload = useCallback(() => refreshRef.current(), [])
  const { data, error } = state
  return { data, error: data ? null : error, stale: data ? error : null, reload }
}

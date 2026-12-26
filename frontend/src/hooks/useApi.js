import { useCallback, useEffect, useRef, useState } from 'react'
import { parseApiError } from '../utils/apiError.js'

/**
 * Loads data when the component appears and whenever a dependency changes. An outdated request is
 * cancelled, so a slow old response can never replace a newer one. If reload() fails, the old data
 * stays next to the error, so nothing typed on the page is lost.
 */
export function useApi(load, deps) {
  const [state, setState] = useState({ data: null, error: null, loading: true })
  const [attempt, setAttempt] = useState(0)
  const lastAttempt = useRef(0)

  useEffect(() => {
    const controller = new AbortController()
    const isReload = attempt !== lastAttempt.current
    lastAttempt.current = attempt
    setState((old) => ({ ...old, error: null, loading: true }))
    load(controller.signal)
      .then((data) => {
        if (!controller.signal.aborted) setState({ data, error: null, loading: false })
      })
      .catch((e) => {
        if (!controller.signal.aborted) {
          const error = parseApiError(e).message
          // Data for other filters would be misleading, so it stays only for a reload.
          setState((old) => ({ data: isReload ? old.data : null, error, loading: false }))
        }
      })
    return () => controller.abort()
    // The caller lists what load depends on.
  }, [...deps, attempt])

  const reload = useCallback(() => setAttempt((n) => n + 1), [])
  const setData = useCallback((change) => {
    setState((old) => ({ ...old, data: typeof change === 'function' ? change(old.data) : change }))
  }, [])
  return { ...state, reload, setData }
}

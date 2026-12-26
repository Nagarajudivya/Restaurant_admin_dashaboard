import { createContext, useCallback, useEffect, useMemo, useState } from 'react'
import * as authApi from '../api/authApi.js'
import { refreshSession, setAccessToken, setSessionExpiredHandler } from '../api/axiosClient.js'
import Alert from '../components/ui/Alert.jsx'
import Button from '../components/ui/Button.jsx'
import { parseApiError } from '../utils/apiError.js'

export const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [startError, setStartError] = useState(null)

  // Reloading the page clears the in-memory token, so try to restore the session from the cookie.
  const restore = useCallback(async () => {
    setLoading(true)
    setStartError(null)
    try {
      setUser((await refreshSession()).user)
    } catch (e) {
      // 401 means not logged in. Anything else is a server or network problem, not a logout.
      if (e.response?.status !== 401) setStartError(parseApiError(e).message)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    setSessionExpiredHandler(() => setUser(null))
    restore()
  }, [restore])

  const startSession = useCallback((data) => {
    setAccessToken(data.accessToken)
    setUser(data.user)
  }, [])

  const login = useCallback(
    async (credentials) => startSession(await authApi.login(credentials)),
    [startSession],
  )
  const register = useCallback(
    async (details) => startSession(await authApi.register(details)),
    [startSession],
  )
  const logout = useCallback(async () => {
    await authApi.logout()
    setAccessToken(null)
    setUser(null)
  }, [])

  /** Needed after changes that affect the user's restaurants, such as a new name. */
  const reloadUser = useCallback(async () => setUser(await authApi.getMe()), [])

  /** The server ends every session when a password changes, so log in again with the new one. */
  const changePassword = useCallback(
    async (currentPassword, newPassword) => {
      await authApi.changePassword({ currentPassword, newPassword })
      startSession(await authApi.login({ email: user.email, password: newPassword }))
    },
    [startSession, user],
  )

  const value = useMemo(
    () => ({ user, loading, login, register, logout, reloadUser, changePassword }),
    [user, loading, login, register, logout, reloadUser, changePassword],
  )
  if (startError) {
    return (
      <main className="mx-auto grid min-h-dvh max-w-md place-content-center gap-3 px-4">
        <Alert>{startError}</Alert>
        <Button variant="secondary" onClick={restore}>
          Try again
        </Button>
      </main>
    )
  }
  return <AuthContext value={value}>{children}</AuthContext>
}

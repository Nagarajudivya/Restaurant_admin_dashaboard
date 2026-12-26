import { createContext, useCallback, useMemo, useState } from 'react'
import { useAuth } from '../hooks/useAuth.js'

export const RestaurantContext = createContext(null)
const STORAGE_KEY = 'selectedRestaurantId'

/** Remembers which restaurant is open. The backend still checks membership on every request. */
export function RestaurantProvider({ children }) {
  const { user } = useAuth()
  const [selectedId, setSelectedId] = useState(() => Number(localStorage.getItem(STORAGE_KEY)))
  const current =
    user.memberships.find((m) => m.restaurantId === selectedId) ?? user.memberships[0] ?? null

  const select = useCallback((id) => {
    localStorage.setItem(STORAGE_KEY, String(id))
    setSelectedId(id)
  }, [])

  const value = useMemo(
    () => ({ current, isOwner: current?.role === 'OWNER', memberships: user.memberships, select }),
    [current, user.memberships, select],
  )
  return <RestaurantContext value={value}>{children}</RestaurantContext>
}

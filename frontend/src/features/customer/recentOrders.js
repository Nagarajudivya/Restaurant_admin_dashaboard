const MAX_AGE = 12 * 60 * 60 * 1000
const storageKey = (token) => `orders:${token}`

/** Orders placed from this phone at this table, newest first, so the customer can find them again. */
export function recentOrders(token) {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey(token)))
    return Array.isArray(saved) ? saved.filter((order) => Date.now() - order.savedAt < MAX_AGE) : []
  } catch {
    return []
  }
}

export function rememberOrder(token, { publicId, orderNumber }) {
  const others = recentOrders(token).filter((order) => order.publicId !== publicId)
  const orders = [{ publicId, orderNumber, savedAt: Date.now() }, ...others].slice(0, 5)
  try {
    localStorage.setItem(storageKey(token), JSON.stringify(orders))
  } catch {
    // The confirmation page still opens; only the shortcut on the menu is missing.
  }
}

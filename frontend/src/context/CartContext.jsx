import { createContext, useMemo, useState } from 'react'
import { loadCart, newOrderKey, saveCart, totalsOf, withQuantity } from '../features/customer/cart.js'

export const CartContext = createContext(null)

/** Combines the stored cart with the current menu, so prices and availability are always fresh. */
export function CartProvider({ token, categories, taxPercent, children }) {
  const [cart, setCart] = useState(() => loadCart(token))

  const value = useMemo(() => {
    const items = new Map(categories.flatMap((category) => category.items).map((item) => [item.id, item]))
    const lines = cart.lines.map((line) => {
      const item = items.get(line.itemId)
      return { ...line, item, orderable: Boolean(item?.available) }
    })
    const orderable = lines.filter((line) => line.orderable)
    const change = (next) => {
      saveCart(token, next)
      setCart(next)
    }
    return {
      lines,
      count: orderable.reduce((sum, line) => sum + line.quantity, 0),
      totals: totalsOf(orderable, taxPercent),
      hasUnavailable: orderable.length < lines.length,
      quantityOf: (itemId) => cart.lines.find((line) => line.itemId === itemId)?.quantity ?? 0,
      setQuantity: (item, quantity) => change({ ...cart, lines: withQuantity(cart.lines, item, quantity) }),
      setNote: (itemId, note) =>
        change({ ...cart, lines: cart.lines.map((l) => (l.itemId === itemId ? { ...l, note } : l)) }),
      /** The key stays the same until the order is confirmed, so trying again cannot order twice. */
      orderKey: () => {
        if (cart.orderKey) return cart.orderKey
        const orderKey = newOrderKey()
        change({ ...cart, orderKey })
        return orderKey
      },
      clear: () => change({ lines: [], orderKey: null }),
    }
  }, [cart, categories, taxPercent, token])

  return <CartContext value={value}>{children}</CartContext>
}

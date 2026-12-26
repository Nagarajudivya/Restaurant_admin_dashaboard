// Pure cart rules, without React, so they are easy to test.

export const MAX_QUANTITY = 50
const MAX_AGE = 6 * 60 * 60 * 1000 // a cart from an earlier visit is forgotten
const EMPTY = { lines: [], orderKey: null }
const storageKey = (token) => `cart:${token}`

/** One cart per QR code, so two restaurants never mix. */
export function loadCart(token) {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey(token)))
    if (Array.isArray(saved?.lines) && Date.now() - saved.savedAt < MAX_AGE) {
      return { lines: saved.lines, orderKey: saved.orderKey }
    }
  } catch {
    // Storage is blocked or damaged: start with an empty cart.
  }
  return EMPTY
}

export function saveCart(token, cart) {
  try {
    if (cart.lines.length === 0) localStorage.removeItem(storageKey(token))
    else localStorage.setItem(storageKey(token), JSON.stringify({ ...cart, savedAt: Date.now() }))
  } catch {
    // The cart still works until the page is closed.
  }
}

/** Prices are never stored here. The name is kept only to show dishes that left the menu. */
export function withQuantity(lines, item, quantity) {
  if (quantity <= 0) return lines.filter((line) => line.itemId !== item.id)
  const capped = Math.min(quantity, MAX_QUANTITY)
  return lines.some((line) => line.itemId === item.id)
    ? lines.map((line) => (line.itemId === item.id ? { ...line, quantity: capped } : line))
    : [...lines, { itemId: item.id, name: item.name, quantity: capped, note: '' }]
}

/**
 * The same calculation as OrderAmounts.java. It works in whole paise, because decimals such as
 * 0.1 + 0.2 are not exact in JavaScript.
 */
export function totalsOf(lines, taxPercent) {
  const subtotal = lines.reduce((sum, line) => sum + Math.round(line.item.price * 100) * line.quantity, 0)
  const tax = Math.floor((subtotal * Math.round(taxPercent * 100) + 5000) / 10000)
  return { subtotal: subtotal / 100, tax: tax / 100, total: (subtotal + tax) / 100 }
}

/**
 * Names one checkout. crypto.randomUUID is not used because browsers offer it only over HTTPS,
 * so it is missing when a phone opens the development server.
 */
export function newOrderKey() {
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 0x0f) | 0x40 // version 4
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  const hex = Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')
  return hex.replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/, '$1-$2-$3-$4-$5')
}

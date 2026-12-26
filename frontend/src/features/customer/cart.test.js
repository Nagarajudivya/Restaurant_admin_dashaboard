import { beforeEach, expect, test } from 'vitest'
import { loadCart, saveCart, totalsOf, withQuantity } from './cart.js'

beforeEach(() => localStorage.clear())

// OrderAmountsTest.java repeats these cases: both sides must round alike.
test.each([
  [480, 5, 24, 504],
  [0.1, 5, 0.01, 0.11],
  [33.33, 18, 6, 39.33],
  [99.9, 12.5, 12.49, 112.39],
  [1.1, 2.25, 0.02, 1.12],
  [250, 0, 0, 250],
])('%s plus %s%% tax', (price, percent, tax, total) => {
  expect(totalsOf([{ item: { price }, quantity: 1 }], percent)).toEqual({ subtotal: price, tax, total })
})

test('quantities are added, limited and removed', () => {
  const soup = { id: 1, name: 'Soup' }
  const lines = withQuantity([], soup, 99)
  expect(lines).toEqual([{ itemId: 1, name: 'Soup', quantity: 50, note: '' }])
  expect(withQuantity(lines, soup, 0)).toEqual([])
})

test('each QR code has its own cart, and old or damaged carts are ignored', () => {
  const lines = [{ itemId: 1, name: 'Soup', quantity: 1, note: '' }]
  saveCart('a', { lines, orderKey: 'k' })
  expect(loadCart('a')).toEqual({ lines, orderKey: 'k' })
  expect(loadCart('b').lines).toEqual([])
  localStorage.setItem('cart:a', JSON.stringify({ lines, savedAt: Date.now() - 7 * 60 * 60 * 1000 }))
  expect(loadCart('a').lines).toEqual([])
  localStorage.setItem('cart:a', '{broken')
  expect(loadCart('a').lines).toEqual([])
})

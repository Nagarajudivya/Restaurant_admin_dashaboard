import { fireEvent, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from '../App.jsx'
import { refreshSession } from '../api/axiosClient.js'
import { cancelOrder, getOrder, getPublicMenu, placeOrder, resolveQr } from '../api/publicApi.js'

vi.mock('../api/publicApi.js')
vi.mock('../api/axiosClient.js', () => ({
  refreshSession: vi.fn(),
  setAccessToken: vi.fn(),
  setSessionExpiredHandler: vi.fn(),
}))

const dish = (id, name, foodType, extra) => ({
  id, name, foodType, description: null, price: 240, imageUrl: null, available: true, ...extra,
})
const context = {
  restaurant: { name: 'Green Leaf', currency: 'INR', taxPercent: 5 },
  table: { tableNumber: 'T1' },
  canOrder: true,
  unavailableReason: null,
}
const categories = [
  {
    id: 1,
    name: 'Starters',
    items: [
      dish(11, 'Paneer Tikka', 'VEG', { description: 'Char-grilled cottage cheese' }),
      dish(12, 'Chicken 65', 'NON_VEG', { available: false }),
    ],
  },
  { id: 2, name: 'Desserts', items: [dish(21, 'Kulfi', 'VEG')] },
]
const open = (path = '/r/green-leaf/t/abc') =>
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )
const dishNames = () => screen.getAllByRole('heading', { level: 3 }).map((h) => h.textContent)

beforeEach(() => {
  vi.resetAllMocks()
  localStorage.clear()
  window.scrollTo = vi.fn()
  resolveQr.mockResolvedValue(context)
  getPublicMenu.mockResolvedValue({ categories })
  // jsdom may not implement modal dialogs.
  HTMLDialogElement.prototype.showModal = function () {
    this.open = true
  }
  HTMLDialogElement.prototype.close = function () {
    this.open = false
    this.dispatchEvent(new Event('close'))
  }
})

test('a scanned code shows the menu without any login', async () => {
  open()
  expect(await screen.findByRole('heading', { name: 'Green Leaf' })).toBeInTheDocument()
  expect(screen.getByText('Table T1')).toBeInTheDocument()
  expect(dishNames()).toEqual(['Paneer Tikka', 'Chicken 65', 'Kulfi'])
  expect(screen.getAllByText('₹240.00')).toHaveLength(3)
  expect(screen.getAllByText('Sold out')).toHaveLength(1)
  expect(screen.getByText('Prices do not include 5% tax.')).toBeInTheDocument()
  expect(document.title).toBe('Green Leaf menu')
  expect(refreshSession).not.toHaveBeenCalled()
})

test('searches names and descriptions, and can be cleared', async () => {
  open()
  const search = await screen.findByRole('searchbox', { name: 'Search the menu' })
  await userEvent.type(search, 'CHEESE grilled')
  expect(dishNames()).toEqual(['Paneer Tikka'])
  await userEvent.clear(search)
  await userEvent.type(search, 'pizza')
  expect(screen.getByText('No dishes match your search.')).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Show the full menu' }))
  expect(dishNames()).toHaveLength(3)
})

test('filters by food type and offers only types on the menu', async () => {
  open()
  const filter = within(await screen.findByRole('group', { name: 'Food type' }))
  expect(filter.getAllByRole('button').map((b) => b.textContent)).toEqual(['All', 'Veg', 'Non-veg'])
  await userEvent.click(filter.getByRole('button', { name: 'Non-veg' }))
  expect(dishNames()).toEqual(['Chicken 65'])
  expect(filter.getByRole('button', { name: 'Non-veg' })).toHaveAttribute('aria-pressed', 'true')
})

test('opens and closes a dish', async () => {
  open()
  await userEvent.click(await screen.findByRole('button', { name: 'Paneer Tikka' }))
  const dialog = await screen.findByRole('dialog', { name: 'Paneer Tikka' })
  await userEvent.click(within(dialog).getByRole('button', { name: 'Close' }))
  await vi.waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(dishNames()).toHaveLength(3)
})

test('a link to a dish can be closed too', async () => {
  open('/r/green-leaf/t/abc?item=21')
  const dialog = await screen.findByRole('dialog', { name: 'Kulfi' })
  await userEvent.click(within(dialog).getByRole('button', { name: 'Close' }))
  await vi.waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(dishNames()).toHaveLength(3)
})

test('the menu can be read while the restaurant is closed', async () => {
  resolveQr.mockResolvedValue({ ...context, canOrder: false, unavailableReason: 'CLOSED' })
  open()
  expect(await screen.findByText(/closed right now/)).toBeInTheDocument()
  expect(dishNames()).toHaveLength(3)
})

test('an empty menu says so', async () => {
  getPublicMenu.mockResolvedValue({ categories: [] })
  open()
  expect(await screen.findByText(/menu is not ready yet/)).toBeInTheDocument()
})

test('a replaced code explains what to do', async () => {
  const gone = {
    response: { status: 410, data: { message: 'This QR code no longer works. Please ask the staff for help.' } },
  }
  resolveQr.mockRejectedValue(gone)
  getPublicMenu.mockRejectedValue(gone)
  open()
  expect(await screen.findByRole('alert')).toHaveTextContent('Please ask the staff')
})

// ----- cart and checkout -----

const click = async (name) => userEvent.click(await screen.findByRole('button', { name }))
const savedOrder = {
  publicId: 'p-1',
  orderNumber: 42,
  tableNumber: 'T1',
  restaurantName: 'Green Leaf',
  status: 'NEW',
  currency: 'INR',
  subtotal: 480,
  taxPercent: 5,
  taxAmount: 24,
  totalAmount: 504,
  specialInstructions: null,
  history: [{ status: 'NEW', reason: null, at: '2026-12-25T10:20:00Z' }],
  items: [{ name: 'Paneer Tikka', unitPrice: 240, quantity: 2, lineTotal: 480, specialInstructions: 'No onion' }],
}
const fillCart = async () => {
  open()
  await click('Add Paneer Tikka')
  await click('One more Paneer Tikka')
  await userEvent.click(screen.getByRole('link', { name: /View cart/ }))
  await userEvent.type(await screen.findByLabelText('Note for Paneer Tikka'), 'No onion')
}

test('orders from the menu to the confirmation', async () => {
  placeOrder.mockResolvedValue(savedOrder)
  getOrder.mockResolvedValue(savedOrder)
  await fillCart()
  await click('Continue')
  await userEvent.type(await screen.findByLabelText('Your name (optional)'), 'Meera')
  await click('Place order, ₹504.00')

  expect(await screen.findByRole('heading', { name: 'Order 42' })).toBeInTheDocument()
  expect(screen.getByRole('status')).toHaveTextContent('Sent, waiting for the restaurant')
  expect(screen.queryByText(/first attempt/)).not.toBeInTheDocument()
  const [order, key] = placeOrder.mock.calls[0]
  expect(order).toEqual({
    qrToken: 'abc',
    customerName: 'Meera',
    customerPhone: null,
    specialInstructions: null,
    expectedTotal: 504,
    items: [{ menuItemId: 11, quantity: 2, specialInstructions: 'No onion' }],
  })
  expect(key).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/)
  expect(localStorage.getItem('cart:abc')).toBeNull()
})

test('trying again after a lost connection uses the same key', async () => {
  placeOrder.mockRejectedValueOnce(new Error('Network Error')).mockResolvedValue(savedOrder)
  getOrder.mockResolvedValue(savedOrder)
  await fillCart()
  await click('Continue')
  await click('Place order, ₹504.00')
  expect(await screen.findByText(/will not be ordered twice/)).toBeInTheDocument()
  await click('Place order, ₹504.00')
  expect(await screen.findByRole('heading', { name: 'Order 42' })).toBeInTheDocument()
  expect(placeOrder.mock.calls[1][1]).toBe(placeOrder.mock.calls[0][1])
})

test('a changed price is shown before ordering again', async () => {
  placeOrder.mockRejectedValue({
    response: { status: 409, data: { code: 'PRICE_CHANGED', message: 'Prices have changed.' } },
  })
  await fillCart()
  await click('Continue')
  getPublicMenu.mockResolvedValue({ categories: [{ id: 1, name: 'Starters', items: [dish(11, 'Paneer Tikka', 'VEG', { price: 300 })] }] })
  await click('Place order, ₹504.00')
  expect(await screen.findByRole('button', { name: 'Place order, ₹630.00' })).toBeEnabled()
  expect(screen.getByRole('alert')).toHaveTextContent('Prices have changed.')
})

test('a refresh keeps the cart, and sold-out dishes must be removed', async () => {
  const lines = [
    { itemId: 21, name: 'Kulfi', quantity: 1, note: '' },
    { itemId: 12, name: 'Chicken 65', quantity: 3, note: '' },
    { itemId: 99, name: 'Old dish', quantity: 1, note: '' },
  ]
  localStorage.setItem('cart:abc', JSON.stringify({ lines, orderKey: null, savedAt: Date.now() }))
  open('/r/green-leaf/t/abc/cart')
  expect(await screen.findByText('Sold out')).toBeInTheDocument()
  expect(screen.getByText('No longer on the menu')).toBeInTheDocument()
  expect(screen.getByText('₹252.00')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled()
  await click('Remove Chicken 65')
  await click('Remove Old dish')
  expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled()
})

test('nothing can be added while ordering is off', async () => {
  resolveQr.mockResolvedValue({ ...context, canOrder: false, unavailableReason: 'CLOSED' })
  open()
  await screen.findByRole('heading', { name: 'Green Leaf' })
  expect(screen.queryByRole('button', { name: /^Add/ })).not.toBeInTheDocument()
})

// ----- tracking -----

const withStatus = (...steps) => ({
  ...savedOrder,
  status: steps.at(-1).status,
  history: [...savedOrder.history, ...steps.map((step) => ({ reason: null, at: '2026-12-25T10:25:00Z', ...step }))],
})

test('the order page follows the status and stops when the order is finished', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  try {
    getOrder.mockResolvedValueOnce(savedOrder)
    getOrder.mockRejectedValueOnce(new Error('Network Error'))
    getOrder.mockResolvedValue(withStatus({ status: 'REJECTED', reason: 'Kitchen is closed' }))
    open('/orders/p-1')
    expect(await screen.findByText(/^Sent, waiting/)).toBeInTheDocument()
    await vi.advanceTimersByTimeAsync(5000)
    expect(await screen.findByText(/Trying to reconnect/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Order 42' })).toBeInTheDocument()
    await vi.advanceTimersByTimeAsync(5000)
    expect(await screen.findByText('Kitchen is closed')).toBeInTheDocument()
    const calls = getOrder.mock.calls.length
    await vi.advanceTimersByTimeAsync(20_000)
    expect(getOrder).toHaveBeenCalledTimes(calls)
  } finally {
    vi.useRealTimers()
  }
})

test('a new order can be cancelled after confirming', async () => {
  getOrder.mockResolvedValueOnce(savedOrder).mockResolvedValue(withStatus({ status: 'CANCELLED' }))
  open('/orders/p-1')
  await click('Cancel order')
  expect(cancelOrder).not.toHaveBeenCalled()
  await click('Yes, cancel')
  expect(await screen.findByText('Cancelled')).toBeInTheDocument()
  expect(cancelOrder).toHaveBeenCalledWith('p-1')
  expect(screen.queryByRole('button', { name: 'Cancel order' })).not.toBeInTheDocument()
})

test('an accepted order cannot be cancelled by the customer', async () => {
  getOrder.mockResolvedValue(withStatus({ status: 'ACCEPTED' }))
  open('/orders/p-1')
  expect(await screen.findByText('Accepted by the restaurant')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Cancel order' })).not.toBeInTheDocument()
})

test('the order page shows which steps are done and which are still to come', async () => {
  getOrder.mockResolvedValue(withStatus({ status: 'ACCEPTED' }, { status: 'PREPARING' }))
  open('/orders/p-1')
  const steps = within(await screen.findByRole('list', { name: 'Progress' })).getAllByRole('listitem')
  expect(steps.map((step) => step.textContent.includes('not yet'))).toEqual([false, false, false, true, true])
  expect(steps[2]).toHaveTextContent('Preparing')
  expect(steps.map((step) => step.getAttribute('aria-current'))).toEqual([null, null, 'step', null, null])
})

test('a refused order shows no steps to come', async () => {
  getOrder.mockResolvedValue(withStatus({ status: 'REJECTED', reason: 'Kitchen is closed' }))
  open('/orders/p-1')
  expect(await screen.findByText('Kitchen is closed')).toBeInTheDocument()
  expect(screen.queryByRole('list', { name: 'Progress' })).not.toBeInTheDocument()
})

test('the category being read is marked', async () => {
  open()
  const tabs = within(await screen.findByRole('navigation', { name: 'Categories' }))
  const top = (id, y) => {
    document.getElementById(`category-${id}`).getBoundingClientRect = () => ({ top: y })
  }
  top(1, 150)
  top(2, 900)
  fireEvent.scroll(window)
  expect(tabs.getByRole('button', { name: 'Starters' })).toHaveAttribute('aria-current', 'true')
  top(1, -500)
  top(2, 100)
  fireEvent.scroll(window)
  expect(tabs.getByRole('button', { name: 'Desserts' })).toHaveAttribute('aria-current', 'true')
  expect(tabs.getByRole('button', { name: 'Starters' })).not.toHaveAttribute('aria-current')
})

test('the menu links to recent orders from this phone', async () => {
  localStorage.setItem('orders:abc', JSON.stringify([{ publicId: 'p-1', orderNumber: 42, savedAt: Date.now() }]))
  open()
  expect(await screen.findByRole('link', { name: 'Order 42' })).toHaveAttribute('href', '/orders/p-1')
})

test('returning to an old menu loads it again, and a failure keeps the page', async () => {
  const now = vi.spyOn(Date, 'now')
  const show = (hidden) => {
    Object.defineProperty(document, 'hidden', { configurable: true, get: () => hidden })
    document.dispatchEvent(new Event('visibilitychange'))
  }
  try {
    open()
    await screen.findByRole('heading', { name: 'Paneer Tikka' })
    getPublicMenu.mockRejectedValue(new Error('Network Error'))
    const start = Date.now()
    show(true)
    now.mockReturnValue(start + 61_000)
    show(false)
    expect(await screen.findByRole('alert')).toHaveTextContent('Cannot reach the server')
    expect(dishNames()).toHaveLength(3)
    getPublicMenu.mockResolvedValue({ categories: [categories[1]] })
    await click('Try again')
    await vi.waitFor(() => expect(dishNames()).toEqual(['Kulfi']))
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  } finally {
    delete document.hidden
    now.mockRestore()
  }
})

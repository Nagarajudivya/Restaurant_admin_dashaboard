import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from '../App.jsx'
import { refreshSession } from '../api/axiosClient.js'
import * as orderApi from '../api/orderApi.js'
import * as reportApi from '../api/reportApi.js'
import { getRestaurant, getSettings } from '../api/restaurantApi.js'

vi.mock('../api/authApi.js')
vi.mock('../api/orderApi.js')
vi.mock('../api/reportApi.js')
vi.mock('../api/restaurantApi.js')
vi.mock('../api/axiosClient.js', () => ({
  refreshSession: vi.fn(),
  setAccessToken: vi.fn(),
  setSessionExpiredHandler: vi.fn(),
}))

const order = (id, status, extra) => ({
  id,
  version: 3,
  orderNumber: id,
  businessDate: '2026-12-25',
  tableNumber: 'T1',
  status,
  customerName: null,
  customerPhone: null,
  specialInstructions: null,
  currency: 'INR',
  taxAmount: 0,
  totalAmount: 90,
  createdAt: new Date().toISOString(),
  items: [{ name: 'Soup', quantity: 1, lineTotal: 90, specialInstructions: 'No salt' }],
  ...extra,
})
const page = (...content) => ({ content, page: 0, totalPages: 1, totalElements: content.length })
const open = (path, role = 'OWNER') => {
  refreshSession.mockResolvedValue({
    accessToken: 't',
    user: {
      id: 1,
      fullName: 'Asha',
      platformRole: null,
      memberships: [{ restaurantId: 1, restaurantName: 'Green Leaf', role }],
    },
  })
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )
}
const card = async (id) => within(await screen.findByRole('article', { name: `Order ${id}` }))

beforeEach(() => {
  vi.resetAllMocks()
  localStorage.clear()
  getRestaurant.mockResolvedValue({ id: 1, name: 'Green Leaf', slug: 'green-leaf', status: 'ACTIVE' })
  getSettings.mockResolvedValue({ currency: 'INR', timezone: 'Asia/Kolkata' })
})

test('staff see the longest waiting order first and can move it on', async () => {
  orderApi.listOrders.mockResolvedValueOnce(page(order(8, 'NEW'), order(7, 'NEW'), order(6, 'READY')))
  orderApi.listOrders.mockResolvedValue(page(order(8, 'NEW'), order(7, 'ACCEPTED'), order(6, 'READY')))
  open('/admin/orders', 'STAFF')
  const column = within(await screen.findByRole('region', { name: 'New' }))
  expect(column.getAllByRole('article').map((a) => a.getAttribute('aria-label'))).toEqual(['Order 7', 'Order 8'])
  expect(document.title).toBe('(2) New orders')

  await userEvent.click((await card(7)).getByRole('button', { name: 'Accept' }))
  expect(orderApi.changeOrderStatus).toHaveBeenCalledWith(1, 7, { status: 'ACCEPTED', reason: null, version: 3 })
  expect(await (await card(7)).findByRole('button', { name: 'Start preparing' })).toBeInTheDocument()
})

test('rejecting needs a reason', async () => {
  orderApi.listOrders.mockResolvedValue(page(order(7, 'NEW')))
  open('/admin/orders')
  await userEvent.click((await card(7)).getByRole('button', { name: 'Reject' }))
  expect((await card(7)).getByRole('button', { name: 'Reject' })).toBeDisabled()
  await userEvent.type(screen.getByLabelText('Reason'), 'No soup today')
  await userEvent.click((await card(7)).getByRole('button', { name: 'Reject' }))
  expect(orderApi.changeOrderStatus).toHaveBeenCalledWith(1, 7, {
    status: 'REJECTED',
    reason: 'No soup today',
    version: 3,
  })
})

test('an order changed by someone else shows a message and reloads', async () => {
  orderApi.listOrders.mockResolvedValueOnce(page(order(7, 'NEW'))).mockResolvedValue(page())
  orderApi.changeOrderStatus.mockRejectedValue({
    response: { status: 409, data: { message: 'Order 7 was changed by someone else.' } },
  })
  open('/admin/orders')
  await userEvent.click((await card(7)).getByRole('button', { name: 'Accept' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('changed by someone else')
  expect(await screen.findByText('No new orders.')).toBeInTheDocument()
})

test('the history can be filtered and shows who did what', async () => {
  orderApi.listOrders.mockResolvedValue(page(order(7, 'REJECTED')))
  orderApi.getOrderDetails.mockResolvedValue({
    order: order(7, 'REJECTED'),
    history: [
      { from: null, to: 'NEW', changedBy: null, reason: null, at: '2026-12-25T10:20:00Z' },
      { from: 'NEW', to: 'REJECTED', changedBy: 'Ravi', reason: 'No soup today', at: '2026-12-25T10:21:00Z' },
    ],
  })
  open('/admin/orders/history')
  await userEvent.selectOptions(await screen.findByLabelText('Status'), 'REJECTED')
  await userEvent.click(await screen.findByRole('button', { name: 'Details of order 7' }))
  expect(await screen.findByText('No soup today')).toBeInTheDocument()
  expect(screen.getByText(/by Ravi/)).toBeInTheDocument()
  expect(orderApi.listOrders.mock.lastCall[1]).toEqual({ status: 'REJECTED', page: 0 })
})

test('reports show figures, a readable chart and tables', async () => {
  reportApi.getSummary.mockResolvedValue({
    orders: 4, completed: 2, cancelled: 1, rejected: 1, sales: 385, averageOrderValue: 192.5,
  })
  reportApi.getDailySales.mockResolvedValue([
    { date: '2026-12-24', orders: 1, sales: 220 },
    { date: '2026-12-25', orders: 3, sales: 165 },
  ])
  reportApi.getMonthlySales.mockResolvedValue([{ month: '2026-01', orders: 9, sales: 990 }])
  reportApi.getPopularItems.mockResolvedValue([{ menuItemId: 1, name: 'Kulfi', quantity: 3, sales: 150 }])
  reportApi.getCategorySales.mockResolvedValue([{ category: 'Desserts', quantity: 3, sales: 150 }])
  open('/admin/reports')
  expect(await screen.findByText('₹192.50')).toBeInTheDocument()
  expect(screen.getByRole('row', { name: 'Kulfi 3 ₹150.00' })).toBeInTheDocument()

  screen.getByRole('group', { name: /Sales chart/ }).focus()
  await userEvent.keyboard('{ArrowLeft}')
  expect(screen.getByRole('status')).toHaveTextContent('₹165.0025 Dec 2026, 3 orders')

  await userEvent.selectOptions(screen.getByLabelText('Period'), 'This year')
  expect(await screen.findByRole('heading', { name: 'Sales by month' })).toBeInTheDocument()
  expect(reportApi.getMonthlySales.mock.lastCall[1]).toEqual({ year: new Date().getFullYear() })
})

test('staff see orders but not reports', async () => {
  open('/admin/reports', 'STAFF')
  expect(await screen.findByRole('heading', { name: 'Green Leaf' })).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Orders' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Reports' })).not.toBeInTheDocument()
})

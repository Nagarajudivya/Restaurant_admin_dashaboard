import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from './App.jsx'
import * as authApi from './api/authApi.js'
import { refreshSession } from './api/axiosClient.js'
import { listCategories, listItems } from './api/menuApi.js'
import { listOrders } from './api/orderApi.js'
import { getPopularItems, getSummary } from './api/reportApi.js'
import { getRestaurant, getSettings, getWorkingHours } from './api/restaurantApi.js'
import { listTables } from './api/tableApi.js'

vi.mock('./api/authApi.js')
vi.mock('./api/menuApi.js')
vi.mock('./api/orderApi.js')
vi.mock('./api/reportApi.js')
vi.mock('./api/restaurantApi.js')
vi.mock('./api/tableApi.js')
vi.mock('./api/axiosClient.js', () => ({
  refreshSession: vi.fn(),
  setAccessToken: vi.fn(),
  setSessionExpiredHandler: vi.fn(),
}))

const owner = {
  id: 1,
  fullName: 'Asha Rao',
  platformRole: null,
  memberships: [{ restaurantId: 1, restaurantName: 'Green Leaf', role: 'OWNER' }],
}
const openApp = (path) =>
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )

beforeEach(() => {
  vi.resetAllMocks()
  refreshSession.mockRejectedValue({ response: { status: 401 } })
  getRestaurant.mockResolvedValue({ id: 1, name: 'Green Leaf', slug: 'green-leaf', status: 'ACTIVE' })
  getWorkingHours.mockResolvedValue([])
  getSettings.mockResolvedValue({ acceptingOrders: true, currency: 'INR', timezone: 'Asia/Kolkata' })
  getSummary.mockResolvedValue({ sales: 504, completed: 3 })
  getPopularItems.mockResolvedValue([{ menuItemId: 1, name: 'Paneer Tikka', quantity: 7 }])
  listItems.mockResolvedValue({
    totalElements: 2,
    content: [
      { id: 1, name: 'Paneer Tikka', categoryId: 5, categoryName: 'Starters', imageUrl: null },
      { id: 2, name: 'Chicken 65', categoryId: 5, categoryName: 'Starters', imageUrl: '/files/a.jpg' },
    ],
  })
  listTables.mockResolvedValue([
    { active: true, qrStatus: 'ACTIVE' },
    { active: false, qrStatus: null },
  ])
  listOrders.mockResolvedValue({
    totalElements: 2,
    content: [{ id: 9, tableNumber: 'T7', status: 'NEW', totalAmount: 252, currency: 'INR' }],
  })
})

test('a guest is sent to login, then to the dashboard after logging in', async () => {
  authApi.login.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  await userEvent.type(await screen.findByLabelText('Email'), 'asha@example.com')
  await userEvent.type(screen.getByLabelText('Password'), 'correct-horse')
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  expect(await screen.findByRole('heading', { name: 'Green Leaf' })).toBeInTheDocument()
})

test('login shows the message sent by the server', async () => {
  authApi.login.mockRejectedValue({
    response: { status: 401, data: { message: 'Email or password is incorrect' } },
  })
  openApp('/login')
  await userEvent.type(await screen.findByLabelText('Email'), 'asha@example.com')
  await userEvent.type(screen.getByLabelText('Password'), 'wrong')
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Email or password is incorrect')
})

test('registration validates before calling the server', async () => {
  openApp('/register')
  await userEvent.type(await screen.findByLabelText('Password'), 'short')
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  expect(screen.getByText('Use at least 10 characters')).toBeInTheDocument()
  expect(screen.getByText('Enter your email')).toBeInTheDocument()
  expect(authApi.register).not.toHaveBeenCalled()
})

test('registration shows field errors from the server', async () => {
  authApi.register.mockRejectedValue({
    response: {
      status: 400,
      data: { message: 'Request validation failed', fieldErrors: [{ field: 'email', message: 'must be valid' }] },
    },
  })
  openApp('/register')
  await userEvent.type(await screen.findByLabelText('Your name'), 'Asha')
  await userEvent.type(screen.getByLabelText('Restaurant name'), 'Green Leaf')
  await userEvent.type(screen.getByLabelText('Email'), 'a@b')
  await userEvent.type(screen.getByLabelText('Password'), 'long-enough-password')
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  expect(await screen.findByText('must be valid')).toBeInTheDocument()
})

test('reloading restores the session, and logging out returns to login', async () => {
  refreshSession.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  await userEvent.click(await screen.findByRole('button', { name: 'Log out' }))
  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
})

test('a restaurant owner cannot open the platform page', async () => {
  refreshSession.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/platform')
  expect(await screen.findByRole('heading', { name: 'Green Leaf' })).toBeInTheDocument()
})

test('a server that is down does not look like a logout', async () => {
  refreshSession.mockRejectedValueOnce(new Error('Network Error')).mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  expect(await screen.findByRole('alert')).toHaveTextContent('Cannot reach the server')
  expect(screen.queryByLabelText('Password')).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByRole('heading', { name: 'Green Leaf' })).toBeInTheDocument()
})

test('the overview shows what still stops customers from ordering', async () => {
  refreshSession.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  expect(await screen.findByRole('link', { name: /Set your opening hours/ })).toHaveAttribute('href', '/admin/hours')
  expect(await screen.findByRole('link', { name: '2 new orders are waiting' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: /Add dishes|Add your tables|missing QR/ })).not.toBeInTheDocument()
})

test('the overview says when the setup is complete', async () => {
  getWorkingHours.mockResolvedValue([{ dayOfWeek: 1 }])
  refreshSession.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  expect(await screen.findByText(/Setup is complete/)).toBeInTheDocument()
})

test('the overview shows today and the popular dishes to the owner', async () => {
  refreshSession.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  expect(await screen.findByText('₹504.00')).toBeInTheDocument()
  expect(screen.getByText('7 sold')).toBeInTheDocument()
  expect(screen.getByText('Table T7')).toBeInTheDocument()
  expect(await screen.findByRole('link', { name: 'Starters 2 dishes' })).toHaveAttribute('href', '/admin/items?category=5')
})

test('without dishes the overview shows food photos that start a category', async () => {
  listItems.mockResolvedValue({ totalElements: 0, content: [] })
  listCategories.mockResolvedValue([])
  refreshSession.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  await userEvent.click(await screen.findByRole('link', { name: 'Main course' }))
  expect(await screen.findByLabelText('Name')).toHaveValue('Main course')
})

test('staff see open orders but the page never asks for sales', async () => {
  const staff = { ...owner, memberships: [{ ...owner.memberships[0], role: 'STAFF' }] }
  refreshSession.mockResolvedValue({ accessToken: 't', user: staff })
  openApp('/admin')
  expect(await screen.findByText('Open orders')).toBeInTheDocument()
  expect(getSummary).not.toHaveBeenCalled()
  expect(screen.queryByText(/^Sales today/)).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Menu items' })).not.toBeInTheDocument()
})

test('the menu button opens the menu, and choosing a page closes it', async () => {
  refreshSession.mockResolvedValue({ accessToken: 't', user: owner })
  openApp('/admin')
  const button = await screen.findByRole('button', { name: 'Menu' })
  await userEvent.click(button)
  expect(button).toHaveAttribute('aria-expanded', 'true')
  await userEvent.keyboard('{Escape}')
  expect(button).toHaveAttribute('aria-expanded', 'false')
  await userEvent.click(button)
  await userEvent.click(screen.getByRole('link', { name: 'Asha Rao' }))
  expect(await screen.findByRole('button', { name: 'Menu' })).toHaveAttribute('aria-expanded', 'false')
})

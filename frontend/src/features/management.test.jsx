import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from '../App.jsx'
import * as authApi from '../api/authApi.js'
import { refreshSession } from '../api/axiosClient.js'
import * as platformApi from '../api/platformApi.js'
import * as restaurantApi from '../api/restaurantApi.js'
import * as staffApi from '../api/staffApi.js'

vi.mock('../api/authApi.js')
vi.mock('../api/platformApi.js')
vi.mock('../api/restaurantApi.js')
vi.mock('../api/staffApi.js')
vi.mock('../api/axiosClient.js', () => ({
  refreshSession: vi.fn(),
  setAccessToken: vi.fn(),
  setSessionExpiredHandler: vi.fn(),
}))

const greenLeaf = { restaurantId: 1, restaurantName: 'Green Leaf', role: 'OWNER' }
const owner = {
  id: 1,
  fullName: 'Asha Rao',
  email: 'asha@example.com',
  platformRole: null,
  mustChangePassword: false,
  memberships: [greenLeaf],
}

function openAs(user, path) {
  refreshSession.mockResolvedValue({ accessToken: 't', user })
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )
}

beforeEach(() => {
  vi.resetAllMocks()
  localStorage.clear()
  restaurantApi.getRestaurant.mockImplementation(async (id) => ({
    id,
    name: id === 1 ? 'Green Leaf' : 'Blue Lotus',
    slug: `place-${id}`,
    status: 'ACTIVE',
  }))
})

test('a temporary password must be replaced before anything else', async () => {
  authApi.changePassword.mockResolvedValue()
  authApi.login.mockResolvedValue({ accessToken: 'n', user: owner })
  openAs({ ...owner, mustChangePassword: true }, '/admin')
  await userEvent.type(await screen.findByLabelText('Temporary password'), 'temporary-pass')
  await userEvent.type(screen.getByLabelText('New password'), 'my-own-password')
  await userEvent.type(screen.getByLabelText('Repeat new password'), 'my-own-password')
  await userEvent.click(screen.getByRole('button', { name: 'Change password' }))
  expect(await screen.findByRole('link', { name: 'Back to dashboard' })).toBeInTheDocument()
  expect(authApi.login).toHaveBeenCalledWith({ email: owner.email, password: 'my-own-password' })
})

test('staff see no owner links and cannot open owner pages', async () => {
  openAs({ ...owner, memberships: [{ ...greenLeaf, role: 'STAFF' }] }, '/admin/staff')
  expect(await screen.findByRole('heading', { name: 'Green Leaf' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Settings' })).not.toBeInTheDocument()
  expect(staffApi.listStaff).not.toHaveBeenCalled()
})

test('switching restaurant loads the other one', async () => {
  const blue = { restaurantId: 2, restaurantName: 'Blue Lotus', role: 'OWNER' }
  openAs({ ...owner, memberships: [greenLeaf, blue] }, '/admin')
  await screen.findByRole('heading', { name: 'Green Leaf' })
  await userEvent.selectOptions(screen.getByLabelText('Restaurant'), 'Blue Lotus')
  expect(await screen.findByRole('heading', { name: 'Blue Lotus' })).toBeInTheDocument()
})

test('Monday hours can be copied to the whole week and saved', async () => {
  restaurantApi.getWorkingHours.mockResolvedValue([])
  restaurantApi.saveWorkingHours.mockResolvedValue([])
  openAs(owner, '/admin/hours')
  await userEvent.click(await screen.findByRole('button', { name: 'Add hours on Monday' }))
  await userEvent.click(screen.getByRole('button', { name: 'Copy to all days' }))
  await userEvent.click(screen.getByRole('button', { name: 'Save hours' }))
  expect(await screen.findByText('Saved')).toBeInTheDocument()
  const [, hours] = restaurantApi.saveWorkingHours.mock.calls[0]
  expect(hours.map((h) => h.dayOfWeek)).toEqual([1, 2, 3, 4, 5, 6, 7])
  expect(hours[6]).toEqual({ dayOfWeek: 7, opensAt: '11:00', closesAt: '23:00' })
})

test('overlapping hours show the reason given by the server', async () => {
  restaurantApi.getWorkingHours.mockResolvedValue([{ dayOfWeek: 1, opensAt: '11:00', closesAt: '15:00' }])
  restaurantApi.saveWorkingHours.mockRejectedValue({
    response: {
      status: 400,
      data: { message: 'x', fieldErrors: [{ field: 'hours', message: 'Opening periods must not overlap' }] },
    },
  })
  openAs(owner, '/admin/hours')
  await userEvent.click(await screen.findByRole('button', { name: 'Save hours' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Opening periods must not overlap')
})

test('settings send tax as a number and reject bad values', async () => {
  restaurantApi.getSettings.mockResolvedValue({
    currency: 'INR',
    timezone: 'Asia/Kolkata',
    taxPercent: 0,
    acceptingOrders: true,
  })
  restaurantApi.updateSettings.mockResolvedValue({})
  openAs(owner, '/admin/settings')
  const tax = await screen.findByLabelText('Tax (%)')
  await userEvent.clear(tax)
  await userEvent.type(tax, '101')
  await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))
  expect(restaurantApi.updateSettings).not.toHaveBeenCalled()
  await userEvent.clear(tax)
  await userEvent.type(tax, '5.5')
  await userEvent.click(screen.getByLabelText(/Accept orders/))
  await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))
  expect(await screen.findByText('Saved')).toBeInTheDocument()
  expect(restaurantApi.updateSettings).toHaveBeenCalledWith(1, {
    currency: 'INR',
    timezone: 'Asia/Kolkata',
    taxPercent: 5.5,
    acceptingOrders: false,
  })
})

test('adding staff clears the form and refreshes the list', async () => {
  staffApi.listStaff
    .mockResolvedValueOnce([])
    .mockResolvedValue([
      { id: 7, fullName: 'Ravi K', email: 'ravi@example.com', role: 'STAFF', active: true },
    ])
  staffApi.createStaff.mockResolvedValue({})
  openAs(owner, '/admin/staff')
  await userEvent.type(await screen.findByLabelText('Name'), 'Ravi K')
  await userEvent.type(screen.getByLabelText('Email'), 'ravi@example.com')
  await userEvent.type(screen.getByLabelText('Temporary password'), 'temporary-pass')
  await userEvent.click(screen.getByRole('button', { name: 'Add staff member' }))
  expect(await screen.findByText('ravi@example.com')).toBeInTheDocument()
  expect(screen.getByLabelText('Name')).toHaveValue('')
})

test('an administrator can search and deactivate a restaurant', async () => {
  const row = { id: 5, name: 'Green Leaf', ownerEmail: 'a@b.c', status: 'ACTIVE', ordersLast30Days: 3 }
  platformApi.getStatistics.mockResolvedValue({ restaurants: 1, activeRestaurants: 1, users: 2, ordersToday: 0 })
  platformApi.listRestaurants.mockResolvedValue({ content: [row], page: 0, totalPages: 1 })
  platformApi.setRestaurantStatus.mockResolvedValue({ ...row, status: 'INACTIVE' })
  openAs({ ...owner, platformRole: 'SUPER_ADMIN', memberships: [] }, '/')
  await userEvent.click(await screen.findByRole('button', { name: 'Deactivate' }))
  expect(await screen.findByRole('button', { name: 'Activate' })).toBeInTheDocument()
  expect(platformApi.setRestaurantStatus).toHaveBeenCalledWith(5, 'INACTIVE')
  await userEvent.type(screen.getByLabelText('Search by restaurant name'), 'leaf')
  await waitFor(() =>
    expect(platformApi.listRestaurants).toHaveBeenLastCalledWith(
      { search: 'leaf', page: 0 },
      expect.anything(),
    ),
  )
})

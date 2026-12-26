import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from '../App.jsx'
import { refreshSession } from '../api/axiosClient.js'
import * as tableApi from '../api/tableApi.js'

vi.mock('../api/authApi.js')
vi.mock('../api/tableApi.js')
vi.mock('../api/axiosClient.js', () => ({
  refreshSession: vi.fn(),
  setAccessToken: vi.fn(),
  setSessionExpiredHandler: vi.fn(),
}))

const table = (id, tableNumber) => ({ id, tableNumber, capacity: 4, active: true })

beforeEach(async () => {
  vi.resetAllMocks()
  localStorage.clear()
  refreshSession.mockResolvedValue({
    accessToken: 't',
    user: {
      id: 1,
      fullName: 'Asha',
      platformRole: null,
      memberships: [{ restaurantId: 1, restaurantName: 'Green Leaf', role: 'OWNER' }],
    },
  })
  tableApi.listTables.mockResolvedValue([table(1, 'T1'), table(2, 'T10'), table(3, 'T2')])
  render(
    <MemoryRouter initialEntries={['/admin/tables']}>
      <App />
    </MemoryRouter>,
  )
  await screen.findByText('T10')
})

test('tables are sorted the way people count', () => {
  const names = screen.getAllByText(/^T\d+$/).map((element) => element.textContent)
  expect(names).toEqual(['T1', 'T2', 'T10'])
})

test('adding a table allows empty seats and clears the form', async () => {
  tableApi.createTable.mockResolvedValue({})
  const seats = screen.getByLabelText('Seats (optional)')
  await userEvent.type(screen.getByLabelText('Table number or name'), 'Patio 3')
  await userEvent.clear(seats)
  await userEvent.type(seats, '0')
  await userEvent.click(screen.getByRole('button', { name: 'Add table' }))
  expect(tableApi.createTable).not.toHaveBeenCalled()
  await userEvent.clear(seats)
  await userEvent.click(screen.getByRole('button', { name: 'Add table' }))
  expect(await screen.findByText('Saved')).toBeInTheDocument()
  expect(tableApi.createTable).toHaveBeenCalledWith(1, { tableNumber: 'Patio 3', capacity: null, active: true })
  expect(screen.getByLabelText('Table number or name')).toHaveValue('')
})

test('a table with orders shows why it was not deleted', async () => {
  tableApi.deleteTable.mockRejectedValue({
    response: { status: 409, data: { message: 'This table has orders' } },
  })
  await userEvent.click(screen.getAllByRole('button', { name: 'Delete' })[0])
  await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('This table has orders')
})

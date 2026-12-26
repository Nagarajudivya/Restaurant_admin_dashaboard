import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from '../App.jsx'
import { refreshSession } from '../api/axiosClient.js'
import * as menuApi from '../api/menuApi.js'
import { getSettings } from '../api/restaurantApi.js'

vi.mock('../api/authApi.js')
vi.mock('../api/menuApi.js')
vi.mock('../api/restaurantApi.js')
vi.mock('../api/axiosClient.js', () => ({
  refreshSession: vi.fn(),
  setAccessToken: vi.fn(),
  setSessionExpiredHandler: vi.fn(),
}))

const starters = { id: 3, name: 'Starters', description: null, displayOrder: 4, active: true, itemCount: 1 }
const tikka = {
  id: 21,
  categoryId: 3,
  categoryName: 'Starters',
  name: 'Paneer Tikka',
  description: null,
  price: 1240.5,
  foodType: 'VEG',
  imageUrl: null,
  available: true,
  displayOrder: 1,
}

function open(path) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )
}

beforeEach(() => {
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
  getSettings.mockResolvedValue({ currency: 'INR' })
  menuApi.listCategories.mockResolvedValue([starters])
  menuApi.listItems.mockResolvedValue({ content: [tikka], page: 0, totalPages: 1 })
})

test('items show the price in rupees and can be marked sold out', async () => {
  menuApi.setItemAvailable.mockResolvedValue({ ...tikka, available: false })
  open('/admin/items')
  expect(await screen.findByText(/₹1,240\.50/)).toBeInTheDocument()
  expect(screen.getByRole('img', { name: 'Vegetarian' })).toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Mark sold out' }))
  expect(await screen.findByText('Sold out')).toBeInTheDocument()
})

test('choosing a category filters the list', async () => {
  open('/admin/items')
  await userEvent.selectOptions(await screen.findByLabelText('Category'), 'Starters')
  await waitFor(() =>
    expect(menuApi.listItems).toHaveBeenLastCalledWith(
      1,
      { categoryId: '3', search: '', page: 0 },
      expect.anything(),
    ),
  )
})

test('deleting asks first, then reloads the list', async () => {
  menuApi.deleteItem.mockResolvedValue()
  open('/admin/items')
  await userEvent.click(await screen.findByRole('button', { name: 'Delete' }))
  expect(menuApi.deleteItem).not.toHaveBeenCalled()
  menuApi.listItems.mockResolvedValue({ content: [], page: 0, totalPages: 0 })
  const question = screen.getByRole('group', { name: 'Delete Paneer Tikka?' })
  await userEvent.click(within(question).getByRole('button', { name: 'Yes, delete' }))
  expect(await screen.findByText('No items found.')).toBeInTheDocument()
  expect(menuApi.deleteItem).toHaveBeenCalledWith(1, 21)
})

test('a new item sends numbers and then opens its edit page', async () => {
  menuApi.createItem.mockResolvedValue({ ...tikka, name: 'Soup' })
  menuApi.getItem.mockResolvedValue({ ...tikka, name: 'Soup' })
  open('/admin/items/new')
  await userEvent.type(await screen.findByLabelText('Name'), 'Soup')
  await userEvent.type(screen.getByLabelText('Price'), '90.555')
  await userEvent.click(screen.getByRole('button', { name: 'Add item' }))
  expect(menuApi.createItem).not.toHaveBeenCalled()
  await userEvent.clear(screen.getByLabelText('Price'))
  await userEvent.type(screen.getByLabelText('Price'), '90.5')
  await userEvent.click(screen.getByRole('button', { name: 'Add item' }))
  expect(await screen.findByText('Upload photo')).toBeInTheDocument()
  expect(menuApi.createItem).toHaveBeenCalledWith(1, {
    name: 'Soup',
    description: '',
    price: 90.5,
    categoryId: 3,
    foodType: 'VEG',
    displayOrder: 0,
    available: true,
  })
})

test('a new category goes after the existing ones', async () => {
  menuApi.createCategory.mockResolvedValue({})
  open('/admin/categories')
  await userEvent.type(await screen.findByLabelText('Name'), 'Mains')
  await userEvent.click(screen.getByRole('button', { name: 'Add category' }))
  expect(menuApi.createCategory).toHaveBeenCalledWith(1, {
    name: 'Mains',
    description: '',
    displayOrder: 5,
    active: true,
  })
})

test('a category that still has items shows why it was not deleted', async () => {
  menuApi.deleteCategory.mockRejectedValue({
    response: { status: 409, data: { message: 'Move or delete the items in this category first' } },
  })
  open('/admin/categories')
  await userEvent.click(await screen.findByRole('button', { name: 'Delete' }))
  await userEvent.click(screen.getByRole('button', { name: 'Yes, delete' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Move or delete the items')
})

test('without categories the items page explains what to do first', async () => {
  menuApi.listCategories.mockResolvedValue([])
  open('/admin/items')
  expect(await screen.findByRole('link', { name: 'Add a category' })).toBeInTheDocument()
})

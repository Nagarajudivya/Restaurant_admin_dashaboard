import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from '../App.jsx'
import { refreshSession } from '../api/axiosClient.js'
import * as qrApi from '../api/qrApi.js'
import { listTables } from '../api/tableApi.js'

vi.mock('../api/authApi.js')
vi.mock('../api/qrApi.js')
vi.mock('../api/tableApi.js')
vi.mock('../api/axiosClient.js', () => ({
  refreshSession: vi.fn(),
  setAccessToken: vi.fn(),
  setSessionExpiredHandler: vi.fn(),
}))

const tables = ['T1', 'T2', 'T10'].map((tableNumber, i) => ({ id: i + 1, tableNumber, active: true }))
const code = (id, status = 'ACTIVE') => ({
  id: id + 50,
  tableId: id,
  tableNumber: tables[id - 1].tableNumber,
  url: 'https://menu.test/r/x/t/abc',
  status,
})
const open = (path) =>
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )

beforeEach(() => {
  vi.resetAllMocks()
  localStorage.clear()
  URL.createObjectURL = vi.fn(() => 'blob:qr')
  URL.revokeObjectURL = vi.fn()
  refreshSession.mockResolvedValue({
    accessToken: 't',
    user: {
      id: 1,
      fullName: 'Asha',
      platformRole: null,
      memberships: [{ restaurantId: 1, restaurantName: 'Green Leaf', role: 'OWNER' }],
    },
  })
  listTables.mockResolvedValue(tables)
  qrApi.getQrImage.mockResolvedValue(new Blob(['<svg/>']))
})

test('creates codes only for tables that have none', async () => {
  qrApi.listQrCodes.mockResolvedValue([code(1)])
  qrApi.generateQrCodes.mockResolvedValue([])
  open('/admin/qr')
  await userEvent.click(await screen.findByRole('button', { name: 'Create 2 missing codes' }))
  expect(qrApi.generateQrCodes).toHaveBeenCalledWith(1, [2, 3])
})

test('replacing warns about the printed code first', async () => {
  qrApi.listQrCodes.mockResolvedValue([code(1)])
  qrApi.replaceQrCode.mockResolvedValue({})
  open('/admin/qr')
  await userEvent.click(await screen.findByRole('button', { name: 'Replace' }))
  expect(screen.getByText(/printed code will stop working/)).toBeInTheDocument()
  expect(qrApi.replaceQrCode).not.toHaveBeenCalled()
  await userEvent.click(screen.getByRole('button', { name: 'Yes, replace' }))
  expect(qrApi.replaceQrCode).toHaveBeenCalledWith(1, 51)
})

test('the print page shows active codes only, in table order', async () => {
  qrApi.listQrCodes.mockResolvedValue([code(3), code(1, 'INACTIVE'), code(2)])
  open('/admin/qr/print')
  const images = await screen.findAllByRole('img')
  expect(images.map((image) => image.alt)).toEqual(['QR code for T2', 'QR code for T10'])
})

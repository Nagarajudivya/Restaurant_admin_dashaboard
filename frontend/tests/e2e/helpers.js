import { randomUUID } from 'node:crypto'
import { expect, test as base } from '@playwright/test'

export const PASSWORD = 'correct-horse-battery'
const PHONE = { viewport: { width: 360, height: 740 }, isMobile: true, hasTouch: true }

/**
 * Adds two things to every test: "phone" opens a customer's page, and any crash in the browser
 * fails the test even when nobody looks at the broken part.
 */
export const test = base.extend({
  crashes: [
    async ({}, use) => {
      const crashes = []
      await use(crashes)
      expect(crashes, 'errors thrown in the browser').toEqual([])
    },
    { auto: true },
  ],
  page: async ({ page, crashes }, use) => {
    page.on('pageerror', (error) => crashes.push(error.message))
    await use(page)
  },
  phone: async ({ browser, crashes }, use) => {
    const context = await browser.newContext(PHONE)
    const phone = await context.newPage()
    phone.on('pageerror', (error) => crashes.push(error.message))
    await use(phone)
    await context.close()
  },
})
export { expect }

export const newEmail = () => `user-${randomUUID()}@e2e.test`

/** Calls the API directly. Tests use it to prepare data that another test already creates by clicking. */
export function apiAs(request, token) {
  return async (method, path, data, headers = {}) => {
    const response = await request.fetch(`/api/v1${path}`, {
      method,
      data,
      headers: token ? { ...headers, Authorization: `Bearer ${token}` } : headers,
    })
    expect(response.ok(), `${method} ${path}: ${response.status()} ${await response.text()}`).toBe(true)
    return response.status() === 204 ? null : response.json()
  }
}

const allDay = [1, 2, 3, 4, 5, 6, 7].flatMap((dayOfWeek) => [
  { dayOfWeek, opensAt: '00:00', closesAt: '12:00' },
  { dayOfWeek, opensAt: '12:00', closesAt: '00:00' },
])

/** An open restaurant with 5% tax, two dishes, table T1 and its QR code. */
export async function openRestaurant(request, name = 'Green Leaf') {
  const email = newEmail()
  const session = await apiAs(request)('POST', '/auth/register', {
    fullName: 'Asha Rao', email, password: PASSWORD, restaurantName: name,
  })
  const api = apiAs(request, session.accessToken)
  const base = `/restaurants/${session.user.memberships[0].restaurantId}`
  await api('PUT', `${base}/working-hours`, { hours: allDay })
  await api('PUT', `${base}/settings`, {
    currency: 'INR', timezone: 'Asia/Kolkata', taxPercent: 5, acceptingOrders: true,
  })
  const category = await api('POST', `${base}/categories`, { name: 'Starters', displayOrder: 1, active: true })
  const dish = (dishName, price, foodType) => ({
    categoryId: category.id, name: dishName, price, foodType, available: true, displayOrder: 1,
  })
  const tikka = await api('POST', `${base}/menu-items`, dish('Paneer Tikka', 240, 'VEG'))
  const chicken = await api('POST', `${base}/menu-items`, dish('Chicken 65', 280, 'NON_VEG'))
  const table = await api('POST', `${base}/tables`, { tableNumber: 'T1', active: true })
  const [code] = await api('POST', `${base}/qr-codes`, { tableIds: [table.id] })

  return {
    email, name, api, base, tikka, chicken, table, code,
    /** Changes some values of a dish. */
    editDish: (item, changes) => api('PUT', `${base}/menu-items/${item.id}`, { ...item, ...changes }),
    order: (item, quantity = 1) =>
      api(
        'POST',
        '/public/orders',
        {
          qrToken: code.token,
          expectedTotal: item.price * quantity * 1.05,
          items: [{ menuItemId: item.id, quantity }],
        },
        { 'Idempotency-Key': randomUUID() },
      ),
  }
}

export async function login(page, email, password = PASSWORD) {
  await page.goto('/login')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page).not.toHaveURL(/\/login/)
  await expect(page.locator('h1').first()).toBeVisible()
}

/** From the menu to the checkout page, with one Paneer Tikka in the cart. */
export async function fillCart(phone, restaurant) {
  await phone.goto(restaurant.code.url)
  await phone.getByRole('button', { name: 'Add Paneer Tikka' }).tap()
  await phone.getByRole('link', { name: /View cart/ }).tap()
  await phone.getByRole('button', { name: 'Continue' }).tap()
}

export const orderCard = (page, number) => page.getByRole('article', { name: `Order ${number}`, exact: true })

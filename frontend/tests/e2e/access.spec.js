import { apiAs, expect, login, newEmail, openRestaurant, orderCard, PASSWORD, test } from './helpers.js'
import { ADMIN } from './ports.js'

test('a new staff member chooses a password, then handles orders only', async ({ page, browser, request }) => {
  const restaurant = await openRestaurant(request)
  await restaurant.order(restaurant.tikka)
  const email = newEmail()
  await login(page, restaurant.email)
  await page.getByRole('link', { name: 'Staff' }).click()
  await page.getByLabel('Name', { exact: true }).fill('Ravi K')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Temporary password').fill(PASSWORD)
  await page.getByRole('button', { name: 'Add staff member' }).click()
  await expect(page.getByText(email)).toBeVisible()

  const context = await browser.newContext()
  const staff = await context.newPage()
  await login(staff, email)
  await expect(staff.getByRole('heading', { name: 'Choose your own password' })).toBeVisible()
  await staff.goto('/admin/orders') // cannot be skipped
  await expect(staff.getByRole('heading', { name: 'Choose your own password' })).toBeVisible()
  await staff.getByLabel('Temporary password').fill(PASSWORD)
  await staff.getByLabel('New password', { exact: true }).fill('my-own-password')
  await staff.getByLabel('Repeat new password').fill('my-own-password')
  await staff.getByRole('button', { name: 'Change password' }).click()
  await staff.getByRole('link', { name: 'Back to dashboard' }).click()

  await expect(staff.getByRole('link', { name: 'Reports' })).toHaveCount(0)
  await staff.getByRole('link', { name: 'Orders', exact: true }).click()
  await orderCard(staff, 1).getByRole('button', { name: 'Accept' }).click()
  await expect(orderCard(staff, 1).getByRole('button', { name: 'Start preparing' })).toBeVisible()

  await page.getByRole('button', { name: 'Deactivate' }).click()
  await expect(page.getByText('Inactive', { exact: true })).toBeVisible()
  await staff.reload()
  await expect(staff.getByText(/not linked to a restaurant/)).toBeVisible()
  await context.close()
})

test('one restaurant cannot reach another', async ({ request }) => {
  const mine = await openRestaurant(request)
  const other = await openRestaurant(request, 'Blue Door')
  await other.order(other.tikka)
  const { accessToken } = await apiAs(request)('POST', '/auth/login', { email: mine.email, password: PASSWORD })
  for (const path of ['', '/orders', '/menu-items', '/tables', '/qr-codes', '/staff', '/settings']) {
    const response = await request.get(`/api/v1${other.base}${path}`, {
      headers: { Authorization: `Bearer ${accessToken}` },
    })
    expect(response.status(), path).toBe(404)
  }
})

test('the platform administrator can stop a restaurant', async ({ page, phone, request }) => {
  const name = `Cafe ${Date.now()}`
  const restaurant = await openRestaurant(request, name)
  await login(page, ADMIN.email, ADMIN.password)
  await page.getByLabel('Search by restaurant name').fill(name)
  const row = page.getByRole('main').getByRole('listitem').filter({ hasText: name })
  await expect(page.getByRole('main').getByRole('listitem')).toHaveCount(1)
  await row.getByRole('button', { name: 'Deactivate' }).click()
  await expect(row.getByRole('button', { name: 'Activate' })).toBeVisible()
  await phone.goto(restaurant.code.url)
  await expect(phone.getByText(/not taking orders here/)).toBeVisible()
})

test('logging out ends the session', async ({ page, request }) => {
  const restaurant = await openRestaurant(request)
  await login(page, restaurant.email)
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Green Leaf' })).toBeVisible()
  await page.getByRole('button', { name: 'Log out' }).click()
  await expect(page.getByRole('heading', { name: 'Log in' })).toBeVisible()
  await page.goto('/admin/orders')
  await expect(page.getByRole('heading', { name: 'Log in' })).toBeVisible()
})

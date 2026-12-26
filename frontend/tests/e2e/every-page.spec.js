import { expect, login, openRestaurant, test } from './helpers.js'

const ownerPages = [
  '/admin', '/admin/orders', '/admin/orders/history', '/admin/reports', '/admin/items', '/admin/items/new',
  '/admin/categories', '/admin/tables', '/admin/qr', '/admin/qr/print', '/admin/profile', '/admin/hours',
  '/admin/staff', '/admin/settings', '/admin/restaurants/new', '/account',
]
const loadsNothing = ['/account', '/admin/restaurants/new']

async function checkPages(page, paths) {
  for (const path of paths) {
    await test.step(path, async () => {
      await page.goto(path)
      await expect(page.locator('h1').first()).toBeVisible()
      await page.waitForLoadState('networkidle')
      await expect(page).toHaveURL(path)
      await expect(page.getByRole('alert')).toHaveCount(0)
      const tooWide = await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)
      expect(tooWide, 'pixels hidden to the side').toBeLessThanOrEqual(0)
    })
  }
}

/** Every page must explain a failure instead of staying empty or loading forever. */
async function checkFailures(page, paths) {
  await page.route(/\/api\/v1\/(?!auth)/, (route) => route.fulfill({ status: 503, body: 'down' }))
  for (const path of paths) {
    await test.step(`${path} while the server fails`, async () => {
      await page.goto(path)
      await expect(page.getByRole('alert').first()).toBeVisible()
      await expect(page.getByRole('button', { name: 'Try again' }).first()).toBeVisible()
    })
  }
}

test('owner pages open on a tablet and explain failures', async ({ page, request }) => {
  const restaurant = await openRestaurant(request)
  await restaurant.order(restaurant.tikka)
  await page.setViewportSize({ width: 768, height: 1024 })
  await login(page, restaurant.email)
  await page.getByRole('button', { name: 'Menu', exact: true }).click()
  await page.getByRole('link', { name: 'Tables', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Tables', level: 1 })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Log out' })).toBeHidden() // the menu closed itself
  await checkPages(page, [...ownerPages, `/admin/items/${restaurant.tikka.id}`])
  await checkFailures(page, ownerPages.filter((path) => !loadsNothing.includes(path)))
})

test('customer pages open on a small phone and explain failures', async ({ phone, request }) => {
  const restaurant = await openRestaurant(request)
  const order = await restaurant.order(restaurant.tikka)
  const menu = new URL(restaurant.code.url).pathname
  const pages = [menu, `${menu}/cart`, `${menu}/checkout`, `/orders/${order.publicId}`]
  await checkPages(phone, pages)
  await checkFailures(phone, pages)
})

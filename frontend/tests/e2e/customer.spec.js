import { expect, fillCart, login, openRestaurant, orderCard, test } from './helpers.js'

test('a lost reply does not order twice', async ({ phone, request }) => {
  const restaurant = await openRestaurant(request)
  await fillCart(phone, restaurant)
  // The server saves the order, but the phone never receives the answer.
  await phone.route('**/public/orders', async (route) => {
    await route.fetch()
    await route.abort()
  }, { times: 1 })
  const placeOrder = phone.getByRole('button', { name: /^Place order/ })
  await placeOrder.tap()
  await expect(phone.getByText(/will not be ordered twice/)).toBeVisible()
  await placeOrder.tap()
  await expect(phone.getByRole('heading', { name: 'Order 1' })).toBeVisible()
  expect((await restaurant.api('GET', `${restaurant.base}/orders`)).totalElements).toBe(1)
})

test('changed prices and sold-out dishes are shown before ordering', async ({ phone, request }) => {
  const restaurant = await openRestaurant(request)
  await fillCart(phone, restaurant)
  await expect(phone.getByRole('button', { name: 'Place order, ₹252.00' })).toBeVisible()

  await restaurant.editDish(restaurant.tikka, { price: 300 })
  await phone.getByRole('button', { name: /^Place order/ }).tap()
  await expect(phone.getByRole('alert')).toContainText('Prices have changed')
  await expect(phone.getByRole('button', { name: 'Place order, ₹315.00' })).toBeEnabled()

  await restaurant.editDish(restaurant.tikka, { price: 300, available: false })
  await phone.getByRole('button', { name: /^Place order/ }).tap()
  await expect(phone.getByText('Not available')).toBeVisible()
  await expect(phone.getByRole('button', { name: /^Place order/ })).toBeDisabled()
})

test('search, filter and the Back button work on the menu', async ({ phone, request }) => {
  const restaurant = await openRestaurant(request)
  await phone.goto(restaurant.code.url)
  const dishes = phone.getByRole('heading', { level: 3 })
  await expect(dishes).toHaveCount(2)
  await phone.getByRole('button', { name: 'Non-veg', exact: true }).tap()
  await expect(dishes).toHaveText(['Chicken 65'])
  await phone.getByRole('button', { name: 'All', exact: true }).tap()
  await phone.getByRole('searchbox').fill('paneer')
  await expect(dishes).toHaveText(['Paneer Tikka'])

  await phone.getByRole('button', { name: 'Paneer Tikka', exact: true }).tap()
  await expect(phone.getByRole('dialog')).toBeVisible()
  await phone.goBack()
  await expect(phone.getByRole('dialog')).toHaveCount(0)
  await expect(phone).toHaveURL(restaurant.code.url)
})

test('the customer can cancel until the restaurant accepts', async ({ page, phone, request }) => {
  const restaurant = await openRestaurant(request)
  const first = await restaurant.order(restaurant.tikka)
  const second = await restaurant.order(restaurant.tikka)
  await phone.goto(`/orders/${first.publicId}`)
  await phone.getByRole('button', { name: 'Cancel order' }).tap()
  await phone.getByRole('button', { name: 'Yes, cancel' }).tap()
  await expect(phone.getByRole('status')).toContainText('Cancelled')

  await login(page, restaurant.email)
  await page.getByRole('link', { name: 'Orders', exact: true }).click()
  await expect(orderCard(page, 2)).toBeVisible()
  await expect(orderCard(page, 1)).toHaveCount(0)
  await phone.goto(`/orders/${second.publicId}`)
  await expect(phone.getByRole('button', { name: 'Cancel order' })).toBeVisible()
  await orderCard(page, 2).getByRole('button', { name: 'Accept' }).click()
  await expect(phone.getByRole('status')).toContainText('Accepted')
  await expect(phone.getByRole('button', { name: 'Cancel order' })).toHaveCount(0)
})

test('a replaced QR code stops working and a closed restaurant takes no orders', async ({ page, phone, request }) => {
  const restaurant = await openRestaurant(request)
  await login(page, restaurant.email)
  await page.getByRole('link', { name: 'QR codes' }).click()
  await page.getByRole('button', { name: 'Replace' }).click()
  await page.getByRole('button', { name: 'Yes, replace' }).click()
  const link = page.getByRole('link', { name: 'Open customer page' })
  await expect(link).not.toHaveAttribute('href', restaurant.code.url)

  await phone.goto(restaurant.code.url)
  await expect(phone.getByRole('alert')).toContainText('no longer works')
  await restaurant.api('PUT', `${restaurant.base}/working-hours`, { hours: [] })
  await phone.goto(await link.getAttribute('href'))
  await expect(phone.getByText(/closed right now/)).toBeVisible()
  await expect(phone.getByRole('heading', { name: 'Paneer Tikka' })).toBeVisible()
  await expect(phone.getByRole('button', { name: /^Add/ })).toHaveCount(0)
})

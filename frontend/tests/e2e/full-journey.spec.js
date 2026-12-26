import { expect, newEmail, orderCard, PASSWORD, test } from './helpers.js'

/** The whole product in one story, using only what a real owner and a real customer can click. */
test('from registering a restaurant to the first sale', async ({ page, phone }) => {
  const menu = page.getByRole('navigation', { name: 'Main' })
  const go = (name) => menu.getByRole('link', { name, exact: true }).click()
  const saved = () => expect(page.getByText('Saved', { exact: true })).toBeVisible()

  await test.step('register', async () => {
    await page.goto('/register')
    await page.getByLabel('Your name').fill('Asha Rao')
    await page.getByLabel('Restaurant name').fill('Green Leaf')
    await page.getByLabel('Email').fill(newEmail())
    await page.getByLabel('Password').fill(PASSWORD)
    await page.getByRole('button', { name: 'Create account' }).click()
    await expect(page.getByRole('heading', { name: 'Before customers can order' })).toBeVisible()
  })

  await test.step('set opening hours and tax', async () => {
    await page.getByRole('link', { name: /Set your opening hours/ }).click()
    await page.getByRole('button', { name: 'Add hours on Monday' }).click()
    await page.getByRole('button', { name: 'Add hours on Monday' }).click()
    for (const [index, opens, closes] of [[0, '00:00', '12:00'], [1, '12:00', '00:00']]) {
      await page.getByLabel('Monday opens at').nth(index).fill(opens)
      await page.getByLabel('Monday closes at').nth(index).fill(closes)
    }
    await page.getByRole('button', { name: 'Copy to all days' }).click()
    await page.getByRole('button', { name: 'Save hours' }).click()
    await saved()
    await go('Settings')
    await page.getByLabel('Tax (%)').fill('5')
    await page.getByRole('button', { name: 'Save changes' }).click()
    await saved()
  })

  await test.step('add a category and a dish with a photo', async () => {
    await go('Categories')
    await page.getByLabel('Name', { exact: true }).fill('Starters')
    await page.getByRole('button', { name: 'Add category' }).click()
    await expect(page.getByText('0 items')).toBeVisible()
    await go('Menu items')
    await page.getByRole('link', { name: 'Add item' }).click()
    await page.getByLabel('Name', { exact: true }).fill('Paneer Tikka')
    await page.getByLabel('Price').fill('240')
    await page.getByRole('button', { name: 'Add item' }).click()
    await page.getByLabel('Upload photo').setInputFiles({
      name: 'dish.png',
      mimeType: 'image/png',
      buffer: await page.screenshot(), // any real picture will do
    })
    await expect(page.getByRole('img', { name: 'Photo' })).toBeVisible()
  })

  await test.step('add a table and its QR code', async () => {
    await go('Tables')
    await page.getByLabel('Table number or name').fill('Patio 3')
    await page.getByRole('button', { name: 'Add table' }).click()
    await expect(page.getByText('Patio 3', { exact: true })).toBeVisible()
    await go('QR codes')
    await page.getByRole('button', { name: 'Create the missing code' }).click()
    const download = page.waitForEvent('download')
    await page.getByRole('button', { name: 'PNG' }).click()
    expect((await download).suggestedFilename()).toBe('table-Patio-3.png')
    await go('Overview')
    await expect(page.getByText(/Setup is complete/)).toBeVisible()
    await go('QR codes')
  })

  await test.step('a customer orders', async () => {
    await phone.goto(await page.getByRole('link', { name: 'Open customer page' }).getAttribute('href'))
    await expect(phone.getByText('Table Patio 3')).toBeVisible()
    await phone.getByRole('button', { name: 'Add Paneer Tikka' }).tap()
    await phone.getByRole('button', { name: 'One more Paneer Tikka' }).tap()
    await phone.getByRole('link', { name: /View cart/ }).tap()
    await phone.getByLabel('Note for Paneer Tikka').fill('No onion')
    await phone.getByRole('button', { name: 'Continue' }).tap()
    await phone.getByLabel('Your name (optional)').fill('Meera')
    await phone.getByRole('button', { name: 'Place order, ₹504.00' }).tap()
    await expect(phone.getByRole('heading', { name: 'Order 1' })).toBeVisible()
  })

  await test.step('the restaurant completes the order and the customer follows it', async () => {
    await go('Orders')
    const card = orderCard(page, 1)
    await expect(card).toContainText('No onion')
    await expect(card).toContainText('Meera')
    for (const [button, customerSees] of [
      ['Accept', 'Accepted by the restaurant'],
      ['Start preparing', 'Being prepared'],
      ['Mark ready', 'Ready'],
      ['Mark served', 'Served'],
      ['Paid, complete', 'Completed'],
    ]) {
      await card.getByRole('button', { name: button }).click()
      await expect(phone.getByRole('status')).toContainText(customerSees)
    }
    await expect(card).toHaveCount(0)
  })

  await test.step('the sale appears in the report', async () => {
    await go('Reports')
    await expect(page.getByRole('row', { name: 'Paneer Tikka 2 ₹480.00' })).toBeVisible()
    await expect(page.getByText('₹504.00').first()).toBeVisible()
  })
})

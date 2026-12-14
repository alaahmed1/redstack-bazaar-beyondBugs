// Browser journeys against a running frontend and a DISPOSABLE backend.
// It registers accounts and places orders: never point it at a database you care about.
//
// Needs: ADMIN_EMAIL, ADMIN_PASSWORD, DEMO_STAFF_PASSWORD, DEMO_VENDOR_PASSWORD
// (the backend started with DEMO_DATA_ENABLED=true and the same values).
// Run: npm run test:e2e   (E2E_URL overrides http://localhost:5173)
import assert from 'node:assert/strict'
import { chromium } from 'playwright-core'

const env = globalThis.process.env
const BASE = env.E2E_URL || 'http://localhost:5173'
for (const key of ['ADMIN_EMAIL', 'ADMIN_PASSWORD', 'DEMO_STAFF_PASSWORD', 'DEMO_VENDOR_PASSWORD']) {
  assert.ok(env[key], `${key} is not set`)
}

const browser = await chromium.launch({ channel: env.E2E_CHANNEL || 'chrome' })
const results = []
const consoleErrors = []
const serverErrors = []

async function newPage() {
  const context = await browser.newContext({ viewport: { width: 1280, height: 800 }, acceptDownloads: true })
  const page = await context.newPage()
  page.setDefaultTimeout(30000)
  page.on('pageerror', (error) => consoleErrors.push(`${page.url()} ${error.message}`))
  page.on('console', (message) => {
    // Failed requests are logged by the browser itself; they are checked via `response`.
    if (message.type() === 'error' && !message.text().startsWith('Failed to load resource')) {
      consoleErrors.push(`${page.url()} ${message.text().slice(0, 200)}`)
    }
  })
  page.on('response', (response) => {
    if (response.status() >= 500) serverErrors.push(`${response.status()} ${response.url()}`)
  })
  return page
}

async function step(name, run) {
  try {
    await run()
    results.push(true)
    console.log(`PASS ${name}`)
  } catch (error) {
    results.push(false)
    console.log(`FAIL ${name}\n     ${error.message.split('\n').slice(0, 3).join('\n     ')}`)
  }
}

const see = (page, text) => page.getByText(text).first().waitFor()
// A waiter is started before the click that triggers it. If the click fails, the
// waiter times out unobserved; mark it handled so only the step fails.
const watch = (promise) => { promise.catch(() => {}); return promise }
const go = (page, path) => page.goto(BASE + path, { waitUntil: 'networkidle' })

async function signIn(page, email, password) {
  await go(page, '/login')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password', { exact: true }).first().fill(password)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await page.waitForFunction(() => Object.keys(sessionStorage).length > 0)
  await page.waitForLoadState('networkidle')
}

// sessionStorage lives per tab, so closing the context is a full sign-out.
const done = (page) => page.context().close()

async function checkLayout(page, paths) {
  for (const [width, height] of [[375, 800], [768, 1000], [1440, 900]]) {
    await page.setViewportSize({ width, height })
    for (const path of paths) {
      await step(`no horizontal overflow ${path} @${width}`, async () => {
        // Client-side navigation keeps the tab's session.
        await page.evaluate((to) => { history.pushState({}, '', to); dispatchEvent(new PopStateEvent('popstate')) }, path)
        await page.waitForLoadState('networkidle')
        await page.waitForTimeout(400)
        const extra = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
        assert.ok(extra <= 1, `page is ${extra}px wider than the viewport`)
      })
    }
  }
  await page.setViewportSize({ width: 1280, height: 800 })
}

// ---- visitor
let page = await newPage()
await step('home page shows products from the backend', async () => {
  await go(page, '/')
  await see(page, /Demo /)
})
await step('catalog search narrows results', async () => {
  await go(page, '/catalog')
  await page.getByLabel('Search products').fill('Puzzle')
  await see(page, 'Demo Puzzle Set')
  await page.getByText('Demo Oak Desk').waitFor({ state: 'detached' })
})
await step('price filter and product details', async () => {
  await go(page, '/catalog')
  await page.getByLabel('Minimum price').fill('80')
  await page.getByLabel('Minimum price').press('Tab')
  await see(page, 'Demo Oak Desk')
  await page.getByText('Demo Puzzle Set').waitFor({ state: 'detached' })
  await page.getByRole('link', { name: /Demo Oak Desk/ }).first().click()
  await page.getByRole('button', { name: 'Add to cart' }).waitFor()
})
await step('protected route redirects a visitor', async () => {
  await go(page, '/admin')
  assert.ok(!new URL(page.url()).pathname.startsWith('/admin') || await page.getByRole('button', { name: 'Sign in', exact: true }).count())
})
await step('unknown product shows an error state, not a blank page', async () => {
  await go(page, '/products/00000000-0000-0000-0000-000000000000')
  await see(page, /no longer exists/i)
})
await checkLayout(page, ['/', '/catalog', '/cart'])
await done(page)

// ---- customer
const email = `ui${Date.now()}@bazaar.test`
const password = `T!${Math.random().toString(36).slice(2)}Aa1`
page = await newPage()
await step('customer registers', async () => {
  await go(page, '/register')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password', { exact: true }).first().fill(password)
  const signup = watch(page.waitForResponse((response) => response.url().endsWith('/api/auth/signup')))
  await page.getByRole('button', { name: 'Create account' }).click()
  assert.ok((await signup).ok(), 'signup request failed')
})
await done(page)

page = await newPage()
let orderPath = ''
await step('customer signs in and session survives a reload', async () => {
  await signIn(page, email, password)
  await page.reload({ waitUntil: 'networkidle' })
  await go(page, '/orders')
  assert.equal(new URL(page.url()).pathname, '/orders')
})
await step('customer adds to cart and changes quantity', async () => {
  await go(page, '/catalog')
  await page.getByLabel('Search products').fill('Puzzle')
  await page.getByRole('link', { name: /Demo Puzzle Set/ }).first().click()
  await page.getByRole('button', { name: 'Add to cart' }).click()
  await go(page, '/cart')
  await page.getByRole('button', { name: /increase/i }).first().click()
  // 2 x 5.250
  await see(page, /10\.500/)
})
await step('customer checks out and sees confirmation', async () => {
  await page.getByRole('button', { name: 'Checkout' }).click()
  await page.getByRole('button', { name: 'Continue to payment' }).click()
  await page.getByRole('button', { name: 'Place order' }).click()
  await page.waitForURL(/\/orders\/.+\/confirmation/)
  orderPath = new URL(page.url()).pathname.replace('/confirmation', '')
  // 10.500 + 5% VAT
  await see(page, /11\.025/)
})
await step('order history, details and invoice download', async () => {
  await go(page, '/orders')
  await see(page, /11\.025/)
  await go(page, orderPath)
  await see(page, /INV-\d{4}-\d{6}/)
  const download = watch(page.waitForEvent('download'))
  await page.getByRole('button', { name: /download/i }).first().click()
  assert.ok((await download).suggestedFilename())
})
await step('customer cannot open the admin area', async () => {
  await go(page, '/admin')
  assert.ok(!new URL(page.url()).pathname.startsWith('/admin') || await page.getByText(/access|permission/i).count())
})
await checkLayout(page, ['/orders', '/cart', '/account'])
await step('sign out does not leak the cart to the next account', async () => {
  await go(page, '/catalog')
  await page.getByLabel('Search products').fill('Plush')
  await page.getByRole('link', { name: /Demo Plush Bear/ }).first().click()
  await page.getByRole('button', { name: 'Add to cart' }).click()
  await go(page, '/account')
  await page.getByRole('button', { name: /sign out/i }).first().click()
  await page.waitForFunction(() => !Object.keys(sessionStorage).some((key) => /auth|token/i.test(key)))
  await signIn(page, 'demo.vendor.approved@bazaar.test', env.DEMO_VENDOR_PASSWORD)
  await go(page, '/cart')
  assert.equal(await page.getByText('Demo Plush Bear').count(), 0, 'previous cart is still visible')
})
await done(page)

// ---- vendor, staff, admin
const roles = [
  ['vendor', 'demo.vendor.approved@bazaar.test', env.DEMO_VENDOR_PASSWORD, ['/vendor', '/vendor/products', '/vendor/products/new', '/vendor/orders']],
  ['staff', 'demo.staff@bazaar.test', env.DEMO_STAFF_PASSWORD, ['/staff/orders', '/staff/scanner']],
  ['admin', env.ADMIN_EMAIL, env.ADMIN_PASSWORD, ['/admin', '/admin/reports', '/admin/vendors', '/admin/products', '/admin/orders', '/admin/scanner']],
]
for (const [role, user, secret, paths] of roles) {
  page = await newPage()
  await step(`${role} signs in`, () => signIn(page, user, secret))
  for (const path of paths) {
    await step(`${role} page renders ${path}`, async () => {
      await go(page, path)
      assert.equal(new URL(page.url()).pathname, path)
      await page.getByRole('heading').first().waitFor()
    })
  }
  await checkLayout(page, paths)
  await done(page)
}

// ---- catalogue sorting and pagination
page = await newPage()
const productPage = (matches) => watch(page.waitForResponse((r) => {
  const url = new URL(r.url())
  return url.pathname === '/api/products' && matches(url.searchParams)
}))
const firstCard = () => page.locator('.bb-grid-products > *').first()
await step('catalog sorts by price in both directions', async () => {
  for (const [label, sort, direction] of [['Price: low to high', 'price,asc', 1], ['Price: high to low', 'price,desc', -1]]) {
    await go(page, '/catalog')
    const loaded = productPage((q) => q.get('sort') === sort)
    await page.getByRole('combobox', { name: 'Sort products' }).or(page.getByRole('textbox', { name: 'Sort products' })).click()
    await page.getByRole('option', { name: label }).click()
    const { content } = await (await loaded).json()
    const prices = content.map((p) => Number(p.price))
    assert.deepEqual(prices, [...prices].sort((a, b) => (a - b) * direction))
    await firstCard().getByText(content[0].name).first().waitFor()
  }
})
await step('catalog moves to the second page', async () => {
  await go(page, '/catalog')
  const loaded = productPage((q) => q.get('page') === '1')
  await page.getByRole('button', { name: 'next page' }).click()
  const body = await (await loaded).json()
  assert.equal(body.number, 1)
  await firstCard().getByText(body.content[0].name).first().waitFor()
})
await done(page)

// ---- API helpers for setting up isolated data
const setup = await browser.newContext()
const basic = (user, secret) => ({ Authorization: `Basic ${globalThis.Buffer.from(`${user}:${secret}`).toString('base64')}` })
async function api(method, path, { as, data } = {}) {
  const response = await setup.request.fetch(`${BASE}/api${path}`, { method, headers: as, data })
  const body = await response.text()
  return { status: response.status(), body: body ? JSON.parse(body) : null }
}
const vendorEmail = 'demo.vendor.approved@bazaar.test'
const vendorAuth = basic(vendorEmail, env.DEMO_VENDOR_PASSWORD)
const staffAuth = basic('demo.staff@bazaar.test', env.DEMO_STAFF_PASSWORD)
const customerAuth = basic(email, password)
const stockOf = async (id) => (await api('GET', `/products/${id}`)).body.stock

const choose = async (field, option) => {
  await page.getByRole('combobox', { name: field }).or(page.getByRole('textbox', { name: field })).click()
  await page.getByRole('option', { name: option }).first().click()
}
const responseTo = (method, pattern) => watch(page.waitForResponse((r) => r.request().method() === method && pattern.test(new URL(r.url()).pathname)))

// ---- vendor product management
page = await newPage()
const price = page.getByLabel('Price (OMR)')
const save = page.getByRole('button', { name: 'Save product' })
const productName = `E2E Scarf ${Date.now()}`
const renamed = `${productName} v2`
let productId = ''
const row = (name) => page.getByRole('row').filter({ hasText: name })

await step('product form rejects a zero price', async () => {
  await signIn(page, vendorEmail, env.DEMO_VENDOR_PASSWORD)
  await go(page, '/vendor/products/new')
  await page.getByLabel('Product name').fill(productName)
  await page.getByLabel('Stock quantity').fill('5')
  await choose('Size', /./)
  await price.fill('0')
  await save.click()
  await see(page, 'Price must be greater than 0')
})
await step('product form rejects a 4th decimal instead of cutting it off', async () => {
  await price.fill('')
  await price.pressSequentially('10.1234')
  assert.equal(await price.inputValue(), '10.1234')
  await save.click()
  await see(page, 'At most 3 decimal places')
})
await step('vendor creates a product, trailing zero accepted', async () => {
  await price.fill('')
  await price.pressSequentially('10.1230')
  const created = responseTo('POST', /^\/api\/products$/)
  await save.click()
  const response = await created
  assert.equal(response.status(), 201)
  const body = await response.json()
  assert.equal(Number(body.price), 10.123)
  productId = body.id
  await page.waitForURL(/\/vendor\/products$/)
})
await step('vendor product list shows the new product', async () => {
  await go(page, '/vendor/products')
  await row(productName).waitFor()
  await see(page, 'Demo Puzzle Set')
})
await step('vendor edits the product', async () => {
  await row(productName).getByRole('link', { name: 'Edit' }).click()
  await page.getByLabel('Product name').fill(renamed)
  const updated = responseTo('PUT', /^\/api\/products\//)
  await save.click()
  assert.equal((await updated).status(), 200)
  await page.waitForURL(/\/vendor\/products$/)
  await row(renamed).waitFor()
})
await step('vendor deletes a product', async () => {
  const doomed = `E2E Doomed ${Date.now()}`
  const made = await api('POST', '/products', { as: vendorAuth, data: { name: doomed, price: 1, stock: 1, category: 'CLOTHES', size: 'M' } })
  assert.equal(made.status, 201)
  await go(page, '/vendor/products')
  await row(doomed).getByRole('button', { name: 'Delete' }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Delete' }).click()
  await row(doomed).waitFor({ state: 'detached' })
  assert.equal((await api('GET', `/products/${made.body.id}`)).status, 404)
})
await done(page)

// ---- order status transitions and cancellation
const placeOrder = async (quantity) => {
  const order = await api('POST', '/orders', { as: customerAuth, data: { items: [{ productId, quantity }] } })
  assert.equal(order.status, 201, JSON.stringify(order.body))
  return order.body.orderId
}
page = await newPage()
async function setStatus(orderId, label) {
  await page.getByLabel('Order ID').fill(orderId)
  await choose('New status', label)
  await page.getByRole('button', { name: 'Update status' }).click()
}
await step('staff moves an order from placed to delivered', async () => {
  await signIn(page, 'demo.staff@bazaar.test', env.DEMO_STAFF_PASSWORD)
  await go(page, '/staff/orders')
  const orderId = await placeOrder(1)
  for (const label of ['Paid', 'Shipped', 'Delivered']) {
    await setStatus(orderId, label)
    await see(page, new RegExp(`is now ${label}`))
  }
})
await step('a skipped status is refused, and cancelling restores stock', async () => {
  const before = await stockOf(productId)
  const orderId = await placeOrder(2)
  assert.equal(await stockOf(productId), before - 2)
  await go(page, '/staff/orders')
  await setStatus(orderId, 'Delivered')
  await see(page, 'Not updated')
  await setStatus(orderId, 'Cancelled')
  await page.getByRole('dialog').getByRole('button', { name: 'Cancel order' }).click()
  await see(page, /is now Cancelled/)
  assert.equal(await stockOf(productId), before)
})

// ---- cart editing, checkout review and customer cancellation
const cartStamp = Date.now()
const catalogue = {
  shirt: { name: `E2E Shirt ${cartStamp}`, price: 10, stock: 3, category: 'CLOTHES', size: 'M' },
  radio: { name: `E2E Radio ${cartStamp}`, price: 100, stock: 5, category: 'ELECTRONICS', warrantyMonths: 12 },
  kite: { name: `E2E Kite ${cartStamp}`, price: 4, stock: 9, category: 'TOYS', minAge: 3 },
}
const { shirt, radio, kite } = catalogue
const shop = await newPage()
const line = (item) => shop.getByRole('group', { name: item.name, exact: true })
const totals = () => shop.getByRole('group', { name: 'Totals' })
const total = (amount) => totals().getByText(amount, { exact: true }).waitFor()
const increase = (item) => shop.getByRole('button', { name: `Increase quantity of ${item.name}` })
const decrease = (item) => shop.getByRole('button', { name: `Decrease quantity of ${item.name}` })
const remove = (item) => shop.getByRole('button', { name: `Remove ${item.name}` })
const cancelButton = () => shop.getByRole('button', { name: 'Cancel Order', exact: true })
const dialog = () => shop.getByRole('dialog')
const shows = (status) => shop.getByText(status, { exact: true }).first().waitFor()
const addToCart = async (item) => {
  await go(shop, `/products/${item.id}`)
  await shop.getByRole('button', { name: 'Add to cart' }).click()
  await see(shop, 'Added to your cart.')
}
const orderViaApi = async (item, quantity, ...statuses) => {
  const made = await api('POST', '/orders', { as: customerAuth, data: { items: [{ productId: item.id, quantity }] } })
  assert.equal(made.status, 201, JSON.stringify(made.body))
  for (const status of statuses) await advance(made.body.orderId, status)
  return made.body.orderId
}
const advance = async (orderId, status) => {
  const moved = await api('PATCH', `/orders/${orderId}/status`, { as: staffAuth, data: { status } })
  assert.equal(moved.status, 200, JSON.stringify(moved.body))
}
const cancelViaApi = (orderId) => api('POST', `/orders/${orderId}/cancel`, { as: customerAuth })
const stocks = () => Promise.all([stockOf(shirt.id), stockOf(radio.id)])

await step('customer adds several products to the cart', async () => {
  for (const item of Object.values(catalogue)) {
    const made = await api('POST', '/products', { as: vendorAuth, data: item })
    assert.equal(made.status, 201, JSON.stringify(made.body))
    item.id = made.body.id
  }
  await signIn(shop, email, password)
  for (const item of Object.values(catalogue)) await addToCart(item)
  await go(shop, '/cart')
  await see(shop, '3 items')
  // 10 + 100 + 4, 2% fee on the radio, then 5% VAT
  await total('114.000')
  await total('2.000')
  await total('5.800')
  await total('121.800')
})
await step('removing one item keeps the others and updates count and totals', async () => {
  await remove(kite).click()
  await line(kite).waitFor({ state: 'detached' })
  await line(shirt).waitFor()
  await line(radio).waitFor()
  await see(shop, '2 items')
  await total('117.600')
})
await step('quantity goes up and down, and stops at the available stock', async () => {
  assert.ok(await decrease(shirt).isDisabled(), 'quantity could go below 1')
  await increase(shirt).click()
  await increase(shirt).click()
  await line(shirt).getByText('No more in stock: all 3 are in your cart.').waitFor()
  assert.ok(await increase(shirt).isDisabled(), 'quantity could exceed stock')
  await total('138.600')
  await decrease(shirt).click()
  await see(shop, '3 items')
  // 120 + 2 fee + 6.100 VAT
  await total('128.100')
})
await step('the cart is unchanged after navigation and refresh', async () => {
  await go(shop, '/catalog')
  await go(shop, '/cart')
  await total('128.100')
  await shop.reload({ waitUntil: 'networkidle' })
  await total('128.100')
  assert.equal(await line(kite).count(), 0, 'removed item came back')
})
await step('stock sold elsewhere is explained and blocks checkout until fixed', async () => {
  const rival = await orderViaApi(shirt, 2)
  await shop.reload({ waitUntil: 'networkidle' })
  await line(shirt).getByText(/Not enough stock: only 1 left/).waitFor()
  assert.ok(await shop.getByRole('button', { name: 'Checkout' }).isDisabled(), 'checkout was allowed')
  assert.equal((await cancelViaApi(rival)).status, 200)
  await shop.reload({ waitUntil: 'networkidle' })
  await total('128.100')
  assert.ok(await shop.getByRole('button', { name: 'Checkout' }).isEnabled())
})
await step('checkout review shows prices and totals, and items can be changed there', async () => {
  await addToCart(kite)
  await go(shop, '/checkout')
  await line(shirt).getByText('10.000').waitFor()
  await line(shirt).getByText('20.000').waitFor()
  for (const label of ['Order subtotal', 'Additional fees', 'VAT (5%)', 'Grand total']) await totals().getByText(label).waitFor()
  await total('132.300')
  await increase(kite).click()
  await total('136.500')
  await remove(kite).click()
  await total('128.100')
})
await checkLayout(shop, ['/cart', '/checkout'])

let uiOrder = ''
await step('checkout places an order with the corrected cart', async () => {
  await go(shop, '/checkout')
  await shop.getByRole('button', { name: 'Continue to payment' }).click()
  await shop.getByRole('button', { name: 'Place order' }).click()
  await shop.waitForURL(/\/orders\/.+\/confirmation/)
  uiOrder = new URL(shop.url()).pathname.split('/')[2]
  await see(shop, /128\.100/)
  assert.deepEqual(await stocks(), [1, 4])
})
await step('a placed order offers cancellation and asks to confirm the entire order', async () => {
  await go(shop, `/orders/${uiOrder}`)
  await cancelButton().click()
  await dialog().getByText(/cancels the entire order/).waitFor()
  await dialog().getByRole('button', { name: 'Keep order' }).click()
  await dialog().waitFor({ state: 'detached' })
  await cancelButton().waitFor()
  assert.deepEqual(await stocks(), [1, 4])
})
await step('a failed cancellation is reported and changes nothing', async () => {
  const pattern = (url) => url.pathname.endsWith('/cancel')
  await shop.route(pattern, (route) => route.fulfill({
    status: 409, contentType: 'application/json',
    body: JSON.stringify({ status: 409, code: 'CONFLICT', message: 'Stock changed concurrently, please retry' }),
  }))
  await cancelButton().click()
  await dialog().getByRole('button', { name: 'Cancel entire order' }).click()
  await dialog().getByRole('alert').filter({ hasText: 'please retry' }).waitFor()
  await dialog().getByRole('button', { name: 'Keep order' }).click()
  await shop.unroute(pattern)
  await cancelButton().waitFor()
  assert.deepEqual(await stocks(), [1, 4])
})
await step('customer cancels the order and the stock returns', async () => {
  await cancelButton().click()
  await dialog().getByRole('button', { name: 'Cancel entire order' }).click()
  await see(shop, 'Your order was cancelled')
  await shows('Cancelled')
  await see(shop, 'Order cancelled')
  await cancelButton().waitFor({ state: 'detached' })
  assert.deepEqual(await stocks(), [3, 5])
})
await step('order history shows the cancellation without signing out', async () => {
  await shop.getByRole('link', { name: 'All orders' }).click()
  await shop.getByRole('article').first().getByText('Cancelled', { exact: true }).waitFor()
})
await step('the invoice of a cancelled order stays viewable and downloadable', async () => {
  await go(shop, `/orders/${uiOrder}`)
  await see(shop, /INV-\d{4}-\d{6}/)
  await see(shop, /kept as a record of the original order/)
  await see(shop, /128\.100/)
  assert.equal(await cancelButton().count(), 0)
  const download = watch(shop.waitForEvent('download'))
  await shop.getByRole('button', { name: /download/i }).first().click()
  assert.ok((await download).suggestedFilename())
})
await step('a second cancellation is rejected and restores nothing more', async () => {
  const again = await cancelViaApi(uiOrder)
  assert.equal(again.status, 409)
  assert.equal(again.body.message, 'This order is already cancelled')
  assert.deepEqual(await stocks(), [3, 5])
})
await step('a paid order can be cancelled', async () => {
  const orderId = await orderViaApi(radio, 2, 'PAID')
  await go(shop, `/orders/${orderId}`)
  await cancelButton().click()
  await dialog().getByRole('button', { name: 'Cancel entire order' }).click()
  await shows('Cancelled')
  assert.equal(await stockOf(radio.id), 5)
})
await step('shipped and delivered orders cannot be cancelled', async () => {
  const orderId = await orderViaApi(radio, 1, 'PAID', 'SHIPPED')
  for (const status of ['Shipped', 'Delivered']) {
    if (status === 'Delivered') await advance(orderId, 'DELIVERED')
    await go(shop, `/orders/${orderId}`)
    await shows(status)
    await shop.reload({ waitUntil: 'networkidle' })
    await shows(status)
    assert.equal(await cancelButton().count(), 0, `cancel offered when ${status}`)
    assert.equal((await cancelViaApi(orderId)).status, 409)
  }
  assert.equal(await stockOf(radio.id), 4)
})
await step('an order shipped while the page is open is refused and refreshed', async () => {
  const orderId = await orderViaApi(radio, 1, 'PAID')
  await go(shop, `/orders/${orderId}`)
  await cancelButton().click()
  await advance(orderId, 'SHIPPED')
  await dialog().getByRole('button', { name: 'Cancel entire order' }).click()
  await dialog().getByText(/because it is shipped/).waitFor()
  await dialog().getByRole('button', { name: 'Keep order' }).click()
  // The timeline always names every step, so wait for the action itself to go.
  await cancelButton().waitFor({ state: 'detached' })
})
await step('an item added while the session is still loading is not lost', async () => {
  const session = (url) => url.pathname === '/api/me'
  await shop.route(session, async (route) => { await shop.waitForTimeout(4000); await route.continue() })
  const restored = watch(shop.waitForResponse((r) => session(new URL(r.url()))))
  await shop.goto(`${BASE}/products/${kite.id}`)
  await shop.getByRole('button', { name: 'Add to cart' }).click()
  await see(shop, 'Added to your cart.')
  await restored
  await shop.unroute(session)
  await go(shop, '/cart')
  // The account's own cart must hold it, not just the guest cart shown while loading.
  const kept = await shop.evaluate((id) => Object.entries(localStorage)
    .some(([key, value]) => key.startsWith('bb.cart:') && value.includes(id)), kite.id)
  assert.ok(kept, 'the item was left in the guest cart')
  await line(kite).waitFor()
})
await step('removing the last item shows the empty cart', async () => {
  await go(shop, '/cart')
  await remove(kite).click()
  await see(shop, 'Your cart is empty')
  await shop.reload({ waitUntil: 'networkidle' })
  await see(shop, 'Your cart is empty')
})
await done(shop)

// ---- scanner
async function lookUp(scope) {
  await go(page, `/${scope}/scanner`)
  await page.getByLabel('Product ID', { exact: true }).fill(productId)
  await page.getByRole('button', { name: 'Look up' }).click()
  await page.getByLabel('Receipt sequence').waitFor()
}
await step('staff adds a delivery by scanning', async () => {
  const before = await stockOf(productId)
  await lookUp('staff')
  await page.getByLabel('Receipt sequence').fill('bbc')
  await page.getByRole('button', { name: 'Add to stock' }).click()
  await see(page, `Added 5 units. Stock is now ${before + 5}.`)
  assert.equal(await stockOf(productId), before + 5)
})
await step('an invalid receipt is refused and changes no stock', async () => {
  const before = await stockOf(productId)
  await page.getByLabel('Receipt sequence').fill('123')
  await page.getByRole('button', { name: 'Add to stock' }).click()
  await see(page, 'Stock not added')
  assert.equal(await stockOf(productId), before)
})
await done(page)

page = await newPage()
await step('admin adds a delivery by scanning', async () => {
  await signIn(page, env.ADMIN_EMAIL, env.ADMIN_PASSWORD)
  const before = await stockOf(productId)
  await lookUp('admin')
  await page.getByLabel('Receipt sequence').fill('bbc')
  await page.getByRole('button', { name: 'Add to stock' }).click()
  await see(page, `Added 5 units. Stock is now ${before + 5}.`)
})

// ---- vendor approval, rejection and blocking
const stamp = Date.now()
const newVendor = { email: `vendor${stamp}@bazaar.test`, shop: `E2E Shop ${stamp}` }
const refused = { email: `refused${stamp}@bazaar.test`, shop: `E2E Refused ${stamp}` }
const newAuth = basic(newVendor.email, password)
const listing = { name: `E2E Listing ${stamp}`, price: 2, stock: 1, category: 'CLOTHES', size: 'M' }
await step('admin sees pending vendors', async () => {
  for (const vendor of [newVendor, refused]) {
    const signup = await api('POST', '/auth/signup', { data: { email: vendor.email, password, accountType: 'VENDOR', shopName: vendor.shop } })
    assert.equal(signup.status, 201)
  }
  assert.equal((await api('POST', '/products', { as: newAuth, data: listing })).status, 403)
  await go(page, '/admin/vendors')
  await row(newVendor.shop).getByText('Pending').waitFor()
})
await step('admin approves a vendor', async () => {
  await page.getByRole('button', { name: `Approve ${newVendor.shop}` }).click()
  await see(page, `${newVendor.shop} is now approved.`)
  await row(newVendor.shop).getByText('Approved').waitFor()
  assert.equal((await api('POST', '/products', { as: newAuth, data: listing })).status, 201)
})
await step('admin rejects an application', async () => {
  await page.getByRole('button', { name: `Reject ${refused.shop}` }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Reject' }).click()
  await row(refused.shop).getByText('Blocked').waitFor()
})

// ---- ownership
const owner = await newPage()
await step('another vendor sees only its own products and cannot edit this one', async () => {
  const adminPage = page
  page = owner
  try {
    await signIn(page, newVendor.email, password)
    await go(page, '/vendor/products')
    await row(listing.name).waitFor()
    assert.equal(await page.getByText(renamed).count(), 0, 'another vendor\'s product is listed')
    await go(page, `/vendor/products/${productId}/edit`)
    await page.getByLabel('Product name').fill('Taken over')
    await page.getByRole('button', { name: 'Save product' }).click()
    await see(page, /do not own this product/i)
    assert.equal((await api('GET', `/products/${productId}`)).body.name, renamed)
  } finally {
    page = adminPage
  }
})
await done(owner)

await step('admin blocks a vendor, which stops its product changes', async () => {
  await go(page, '/admin/vendors')
  await page.getByRole('button', { name: `Block ${newVendor.shop}` }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Block' }).click()
  await see(page, `${newVendor.shop} is now blocked.`)
  assert.equal((await api('POST', '/products', { as: newAuth, data: listing })).status, 403)
})
await done(page)

// ---- unauthorized access
page = await newPage()
await step('a visitor is sent to sign in from every protected area', async () => {
  for (const path of ['/vendor/products', '/staff/scanner', '/admin/vendors', '/orders']) {
    await go(page, path)
    await page.waitForURL(/\/login$/)
  }
})
await step('a customer gets "No access" on staff, vendor and admin pages', async () => {
  await signIn(page, email, password)
  for (const path of ['/vendor/products', '/staff/scanner', '/admin/vendors']) {
    await go(page, path)
    await page.waitForURL(/\/no-access$/)
  }
})
await step('the barcode decoder is public', async () => {
  const visitor = await newPage()
  try {
    await go(visitor, '/')
    await visitor.getByRole('link', { name: 'Barcode decoder' }).click()
    await visitor.getByRole('textbox', { name: 'Barcode sequence' }).fill('abbcc')
    await visitor.getByRole('button', { name: 'Decode' }).click()
    await visitor.getByRole('status').filter({ hasText: '[2, 6]' }).waitFor()
  } finally {
    await done(visitor)
  }
})
await step('the API refuses what the pages hide', async () => {
  assert.equal((await api('GET', '/admin/vendors', { as: vendorAuth })).status, 403)
  assert.equal((await api('GET', '/products/mine', { as: customerAuth })).status, 403)
})
await done(page)
await setup.close()

await step('backend-down shows a readable error', async () => {
  page = await newPage()
  // Match the pathname: a '**/api/**' glob would also block Vite's /src/api/ modules.
  await page.route((url) => url.pathname.startsWith('/api/'), (route) => route.abort('connectionrefused'))
  await go(page, '/catalog')
  await see(page, /cannot reach the server|try again/i)
  await done(page)
})

await browser.close()

console.log(`\nUncaught/console errors: ${consoleErrors.length}`)
for (const line of [...new Set(consoleErrors)].slice(0, 10)) console.log(`  ${line}`)
console.log(`5xx responses: ${serverErrors.length}`)
for (const line of [...new Set(serverErrors)].slice(0, 10)) console.log(`  ${line}`)
const failed = results.filter((ok) => !ok).length
console.log(`\nTOTAL ${results.length}  PASS ${results.length - failed}  FAIL ${failed}`)
globalThis.process.exitCode = failed || serverErrors.length ? 1 : 0

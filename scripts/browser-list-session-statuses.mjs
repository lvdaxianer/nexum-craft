import { chromium } from '../frontend/node_modules/playwright/index.mjs'

const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const username = process.env.NEXUM_TEST_USERNAME ?? 'admin'
const password = process.env.NEXUM_TEST_PASSWORD
if (!password) throw new Error('NEXUM_TEST_PASSWORD is required')
function captchaCode(source) {
  const svg = Buffer.from(source.split(',')[1] ?? '', 'base64').toString('utf8')
  return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? ''
}
const browser = await chromium.launch({ headless: false, executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' })
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
let page = await context.newPage()
try {
  await page.goto(`${baseURL}/login`, { waitUntil: 'domcontentloaded', timeout: 20_000 })
  await page.getByLabel('用户名').fill(username)
  await page.getByLabel('密码').fill(password)
  const image = await page.getByTestId('captcha-image').getAttribute('src')
  await page.getByLabel('验证码').fill(captchaCode(image ?? ''))
  await page.getByRole('button', { name: '进入工作台' }).click()
  await page.waitForTimeout(3_000)
  await page.close()
  page = await context.newPage()
  let payload
  page.on('response', async response => {
    if (!new URL(response.url()).pathname.includes('/api/v1/sessions')) return
    try { payload = await response.json() } catch {}
  })
  await page.goto(`${baseURL}/sessions`, { waitUntil: 'commit', timeout: 15_000 })
  await page.locator('.session-row').first().waitFor({ state: 'visible', timeout: 15_000 }).catch(() => {})
  await page.waitForTimeout(3_000)
  const items = payload?.data?.items ?? []
  const domRows = await page.locator('.session-row').count()
  const body = (await page.locator('body').innerText()).slice(0, 300)
  const rows = await page.locator('.session-row').evaluateAll(elements => elements.map(element => ({ id: element.getAttribute('data-session-id'), text: element.textContent?.replace(/\s+/g, ' ').trim(), className: element.className })))
  const fullText = await page.locator('body').innerText()
  console.log(JSON.stringify({ total: payload?.data?.totalElements ?? items.length, domRows, progressMentions: fullText.match(/进行中/g)?.length ?? 0, rows, body, sessions: items.map(item => ({ id: item.id, title: item.title, status: item.status, lastMessage: item.lastMessage })) }))
} finally {
  await context.close()
  await browser.close()
}

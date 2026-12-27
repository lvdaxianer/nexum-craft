import { chromium } from '../frontend/node_modules/playwright/index.mjs'

const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const firstSessionID = '01a2b5d5-6bef-7000-a81d-095d0955c354'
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
await page.goto(`${baseURL}/login`, { waitUntil: 'domcontentloaded', timeout: 20_000 })
await page.getByLabel('用户名').fill(username)
await page.getByLabel('密码').fill(password)
const image = await page.getByTestId('captcha-image').getAttribute('src')
await page.getByLabel('验证码').fill(captchaCode(image ?? ''))
const loginResponsePromise = page.waitForResponse(response => response.url().endsWith('/api/v1/auth/login'))
await page.getByRole('button', { name: '进入工作台' }).click()
await loginResponsePromise
await page.waitForTimeout(2_000)

await page.close()
page = await context.newPage()

let sessionList
page.on('response', response => {
  const pathname = new URL(response.url()).pathname
  if (pathname !== '/api/v1/sessions') return
  response.json().then(payload => { sessionList = payload }).catch(() => {})
})

await page.goto(`${baseURL}/sessions?session=${encodeURIComponent(firstSessionID)}`, {
  waitUntil: 'commit',
  timeout: 15_000,
})
await page.waitForTimeout(3_000)
if (!sessionList?.data?.items) throw new Error('real session list was not observed in the page')
const requestedCount = Math.max(7, Number(process.env.COUNT ?? 15))
const sessionIDs = [
  firstSessionID,
  ...sessionList.data.items.map(session => session.id).filter(id => id !== firstSessionID),
].slice(0, requestedCount)
if (sessionIDs.length < 7) {
  throw new Error(`expected at least 7 real sessions, got ${sessionIDs.length}`)
}
console.log(JSON.stringify({ available: sessionList.data.totalElements, selected: sessionIDs.length }))

const results = []
const requestStats = []
page.on('request', request => {
  const pathname = new URL(request.url()).pathname
  if (pathname.includes('/api/v1/')) requestStats.push(`>${request.method()} ${pathname}`)
})
page.on('response', response => {
  const pathname = new URL(response.url()).pathname
  if (pathname.includes('/api/v1/')) requestStats.push(`<${response.status()} ${pathname}`)
})
for (const [index, id] of sessionIDs.entries()) {
  const started = Date.now()
  let navigation = 'ok'
  try {
    const target = `/sessions?session=${encodeURIComponent(id)}`
    if (index > 0) {
      await page.evaluate((path) => {
        history.pushState({}, '', path)
        window.dispatchEvent(new PopStateEvent('popstate'))
      }, target)
      await page.waitForFunction((path) => window.location.pathname + window.location.search === path, target, { timeout: 5_000 })
    }
  } catch (error) {
    navigation = error instanceof Error ? error.message.split('\n')[0] : String(error)
  }
  await page.waitForTimeout(3_000)
  const loadingWaitStarted = Date.now()
  await page.waitForFunction(() => !Array.from(document.querySelectorAll('[role="status"]'))
    .some(element => element.textContent?.includes('正在加载聊天')), { timeout: 12_000 }).catch(() => {})
  const result = {
    index: index + 1,
    id,
    navigation,
    elapsedMs: Date.now() - started,
    url: page.url(),
    loading: await page.getByText('正在加载聊天').count().catch(() => -1),
    unavailable: await page.getByText('会话不可用').count().catch(() => -1),
    chat: await page.locator('[data-testid="session-chat-pane"]').count().catch(() => -1),
    settledLoadingMs: Date.now() - loadingWaitStarted,
    recentRequests: requestStats.splice(-12),
  }
  results.push(result)
  console.log(JSON.stringify(result))
}
console.log(JSON.stringify({ completed: results.length, failures: results.filter(result => result.navigation !== 'ok' || result.loading !== 0 || result.unavailable !== 0 || result.chat !== 1).length }))
await context.close()
await browser.close()

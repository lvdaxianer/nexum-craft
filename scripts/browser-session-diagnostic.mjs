import { chromium } from '../frontend/node_modules/playwright/index.mjs'

const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const username = process.env.NEXUM_TEST_USERNAME ?? 'admin'
const password = process.env.NEXUM_TEST_PASSWORD
if (!password) throw new Error('NEXUM_TEST_PASSWORD is required')
const sessionIDs = [
  '01a2b5d5-6bef-7000-a81d-095d0955c354',
  '01a2b5d5-76a0-7000-afba-3726c1021f60',
  '01a2b5d5-8190-7000-a570-194b2feabf56',
  '01a2b5d5-8d68-7000-939f-1f78ad61c399',
  '01a2b5d5-9846-7000-b006-678626ae430f',
  '01a2b5d5-a2e6-7000-a585-8954cb056dd7',
  '01a2b5d5-adcd-7000-a255-b5cfe3109a96',
]

function captchaCode(source) {
  const svg = Buffer.from(source.split(',')[1] ?? '', 'base64').toString('utf8')
  return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? ''
}

async function login(page) {
  await page.goto(`${baseURL}/login`, { waitUntil: 'domcontentloaded', timeout: 20_000 })
  await page.getByLabel('用户名').fill(username)
  await page.getByLabel('密码').fill(password)
  const image = await page.getByTestId('captcha-image').getAttribute('src')
  await page.getByLabel('验证码').fill(captchaCode(image ?? ''))
  await page.getByRole('button', { name: '进入工作台' }).click()
  await page.waitForTimeout(3_000)
  if (page.url().endsWith('/login')) throw new Error(`login did not redirect: ${page.url()}`)
}

const browser = await chromium.launch({ headless: false, executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' })
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const seed = await context.newPage()
await login(seed)
const pageCount = Math.min(Number(process.env.PAGE_COUNT ?? sessionIDs.length), sessionIDs.length)
await seed.close()
const pages = []
for (let i = 0; i < pageCount; i += 1) pages.push(await context.newPage())

for (const [index, page] of pages.entries()) {
  const id = sessionIDs[index]
  const stats = { index: index + 1, id, requests: {}, responses: {}, failures: [], console: [] }
  page.on('request', request => {
    const pathname = new URL(request.url()).pathname
    if (pathname.includes('/api/v1/')) stats.requests[pathname.split('/nexum/').at(-1)] = (stats.requests[pathname.split('/nexum/').at(-1)] ?? 0) + 1
  })
  page.on('response', response => {
    const pathname = new URL(response.url()).pathname
    if (pathname.includes('/api/v1/')) {
      const key = pathname.split('/nexum/').at(-1)
      stats.responses[`${response.status()} ${key}`] = (stats.responses[`${response.status()} ${key}`] ?? 0) + 1
    }
  })
  page.on('requestfailed', request => stats.failures.push(`${request.method()} ${new URL(request.url()).pathname} ${request.failure()?.errorText ?? ''}`))
  page.on('console', message => { if (message.type() === 'error') stats.console.push(message.text()) })
  const target = `${baseURL}/sessions?session=${encodeURIComponent(id)}`
  try {
    await page.goto(target, { waitUntil: 'commit', timeout: 10_000 })
  } catch (error) {
    stats.navigation = error instanceof Error ? error.message : String(error)
  }
  await page.waitForTimeout(7_000)
  stats.url = page.url()
  stats.loading = await page.getByText('正在加载聊天').count().catch(() => -1)
  stats.unavailable = await page.getByText('会话不可用').count().catch(() => -1)
  stats.task = await page.locator('[data-testid="session-chat-pane"]').count().catch(() => -1)
  console.log(JSON.stringify(stats))
}

await context.close()
await browser.close()

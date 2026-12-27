import { chromium } from '../frontend/node_modules/playwright/index.mjs'
const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const username = process.env.NEXUM_TEST_USERNAME ?? 'admin'
const password = process.env.NEXUM_TEST_PASSWORD
const id = process.env.SESSION_ID
if (!password || !id) throw new Error('NEXUM_TEST_PASSWORD and SESSION_ID are required')
function captchaCode(source) { const svg = Buffer.from(source.split(',')[1] ?? '', 'base64').toString('utf8'); return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? '' }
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
  const events = []
  page.on('response', response => {
    const url = new URL(response.url())
    if (url.pathname.includes('/api/v1/')) events.push(`${response.status()} ${url.pathname}`)
  })
  await page.goto(`${baseURL}/sessions?session=${encodeURIComponent(id)}`, { waitUntil: 'commit', timeout: 15_000 }).catch(() => {})
  for (const delay of [3_000, 10_000, 20_000]) {
    await page.waitForTimeout(delay === 3_000 ? 3_000 : delay - (delay === 10_000 ? 3_000 : 10_000))
    const body = await page.locator('body').innerText({ timeout: 10_000 }).catch(() => '')
    const timer = body.match(/任务耗时\s+(\d{2}:\d{2}:\d{2})\s+(运行中|等待中|已完成)/)?.[0] ?? ''
    console.log(JSON.stringify({ afterMs: delay, loading: body.includes('正在加载聊天'), unavailable: body.includes('会话不可用'), timer, tools: (body.match(/工具调用|工具结果/g) ?? []).length, hasSleep: body.includes('sleep 7200'), tail: body.slice(-500), events: events.slice(-20) }))
  }
} finally { await context.close(); await browser.close() }

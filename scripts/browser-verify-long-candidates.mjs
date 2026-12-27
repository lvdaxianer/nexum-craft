import { chromium } from '../frontend/node_modules/playwright/index.mjs'

const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const username = process.env.NEXUM_TEST_USERNAME ?? 'admin'
const password = process.env.NEXUM_TEST_PASSWORD
if (!password) throw new Error('NEXUM_TEST_PASSWORD is required')
const candidates = [
  ['并发长任务验收-3', '01a2b5c4-db11-7000-b28a-93cfd5a8ad86'],
  ['并发长任务验收-2', '01a2b5c4-ef69-7000-a0e4-384ae6e83edd'],
  ['安全长任务', '01a2b587-f7bd-7000-930e-2d894e3f27e8'],
  ['并发长任务验收-5', '01a2b5c4-b262-7000-9d95-65bbee6ab383'],
]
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
  for (const [title, id] of candidates) {
    await page.goto(`${baseURL}/sessions?session=${encodeURIComponent(id)}`, { waitUntil: 'commit', timeout: 15_000 }).catch(() => {})
    await page.waitForTimeout(2_500)
    const body = await page.locator('body').innerText({ timeout: 10_000 }).catch(() => '')
    const timer = body.match(/任务耗时\s+(\d{2}:\d{2}:\d{2})\s+(运行中|等待中|已完成)/)?.[0] ?? ''
    console.log(JSON.stringify({ title, id, loading: body.includes('正在加载聊天'), unavailable: body.includes('会话不可用'), running: timer.includes('运行中'), timer, hasReply: /sleep\s+\d+|已启动|正在持续运行|该进程存活/.test(body) }))
  }
} finally {
  await context.close()
  await browser.close()
}

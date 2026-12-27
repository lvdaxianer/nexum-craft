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
  await page.goto(`${baseURL}/sessions`, { waitUntil: 'commit', timeout: 15_000 })
  await page.getByTestId('create-session').click()
  await page.waitForFunction(() => new URL(location.href).searchParams.has('session'), { timeout: 15_000 })
  const id = new URL(page.url()).searchParams.get('session')
  const composer = page.getByPlaceholder('描述下一步 Coding 任务…')
  await composer.waitFor({ state: 'visible', timeout: 15_000 })
  await composer.fill('并发 2 小时验收任务-10：请在当前工作区只运行安全的 sleep 7200，保持任务至少 2 小时，不要提前结束。任务期间保持会话运行；完成后只回复“并发验收任务 10 完成”。')
  await composer.press('Enter')
  await page.waitForTimeout(5_000)
  const body = await page.locator('body').innerText()
  console.log(JSON.stringify({ id, url: page.url(), running: body.includes('运行中'), hasSleep: body.includes('sleep 7200'), loading: body.includes('正在加载聊天') }))
} finally {
  await context.close()
  await browser.close()
}

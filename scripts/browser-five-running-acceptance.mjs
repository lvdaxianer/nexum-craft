import { chromium } from '../frontend/node_modules/playwright/index.mjs'

const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const username = process.env.NEXUM_TEST_USERNAME ?? 'admin'
const password = process.env.NEXUM_TEST_PASSWORD
if (!password) throw new Error('NEXUM_TEST_PASSWORD is required')

function captchaCode(source) {
  const svg = Buffer.from(source.split(',')[1] ?? '', 'base64').toString('utf8')
  return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? ''
}

const browser = await chromium.launch({
  headless: false,
  executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
})
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const page = await context.newPage()

try {
  await page.goto(`${baseURL}/login`, { waitUntil: 'domcontentloaded', timeout: 20_000 })
  await page.getByLabel('用户名').fill(username)
  await page.getByLabel('密码').fill(password)
  const image = await page.getByTestId('captcha-image').getAttribute('src')
  await page.getByLabel('验证码').fill(captchaCode(image ?? ''))
  const loginResponsePromise = page.waitForResponse(response => response.url().endsWith('/api/v1/auth/login'))
  await page.getByRole('button', { name: '进入工作台' }).click()
  await loginResponsePromise

  let sessionList
  page.on('response', response => {
    if (new URL(response.url()).pathname !== '/api/v1/sessions') return
    response.json().then(payload => { sessionList = payload }).catch(() => {})
  })
  await page.goto(`${baseURL}/sessions`, { waitUntil: 'commit', timeout: 15_000 })
  await page.waitForTimeout(3_000)
  if (!sessionList?.data?.items) throw new Error('real session list was not observed in the page')

  const sessions = sessionList.data.items
    .filter(session => session.id && session.status !== 'ARCHIVED')
    .slice(0, 5)
  if (sessions.length < 5) throw new Error(`expected 5 real sessions, got ${sessions.length}`)
  console.log(JSON.stringify({ selected: sessions.map(session => ({ id: session.id, title: session.title, status: session.status })) }))

  const promptResponses = new Map()
  page.on('response', response => {
    const url = new URL(response.url())
    if (response.request().method() !== 'POST' || !url.pathname.includes('/prompt')) return
    const id = url.pathname.match(/session\/([^/]+)\/prompt/)?.[1]
    if (id) promptResponses.set(id, response.status())
  })

  const taskPrompt = (ordinal) => `并发浏览器验收任务 ${ordinal}：请在当前工作区执行安全的 sleep 1200，保持任务至少 20 分钟，不要提前结束。任务期间保持会话运行；完成后只回复“并发验收任务 ${ordinal} 完成”。`
  for (const [index, session] of sessions.entries()) {
    const path = `/sessions?session=${encodeURIComponent(session.id)}`
    await page.evaluate((target) => {
      history.pushState({}, '', target)
      window.dispatchEvent(new PopStateEvent('popstate'))
    }, path)
    await page.waitForFunction(target => window.location.pathname + window.location.search === target, path, { timeout: 5_000 })
    await page.waitForTimeout(1_500)
    const composer = page.getByPlaceholder('描述下一步 Coding 任务…')
    await composer.waitFor({ state: 'visible', timeout: 15_000 })
    await composer.fill(taskPrompt(index + 1))
    await composer.press('Enter')
    await page.waitForTimeout(1_500)
    console.log(JSON.stringify({ submitted: index + 1, id: session.id, promptStatus: promptResponses.get(session.id) ?? null }))
  }

  const checks = []
  for (let round = 0; round < 3; round += 1) {
    for (const [index, session] of sessions.entries()) {
      const started = Date.now()
      const path = `/sessions?session=${encodeURIComponent(session.id)}`
      await page.evaluate((target) => {
        history.pushState({}, '', target)
        window.dispatchEvent(new PopStateEvent('popstate'))
      }, path)
      await page.waitForFunction(target => window.location.pathname + window.location.search === target, path, { timeout: 5_000 })
      await page.waitForTimeout(2_000)
      const loading = await page.getByText('正在加载聊天').count()
      const unavailable = await page.getByText('会话不可用').count()
      const chat = await page.locator('[data-testid="session-chat-pane"]').count()
      const runningText = await page.getByText('运行中').count()
      const userPrompt = await page.getByText(`并发浏览器验收任务 ${index + 1}`).count()
      const visibleText = (await page.locator('body').innerText()).includes(`并发浏览器验收任务 ${index + 1}`)
      const replyText = (await page.locator('body').innerText()).includes('sleep 1200')
      const check = {
        round: round + 1,
        index: index + 1,
        id: session.id,
        elapsedMs: Date.now() - started,
        loading,
        unavailable,
        chat,
        runningText,
        userPrompt,
        visibleText,
        replyText,
        url: page.url(),
      }
      checks.push(check)
      console.log(JSON.stringify(check))
    }
  }
  const failures = checks.filter(check => check.loading !== 0 || check.unavailable !== 0 || check.chat !== 1 || !check.visibleText)
  console.log(JSON.stringify({ rounds: 3, switches: checks.length, failures: failures.length, promptResponses: Object.fromEntries(promptResponses) }))
  if (failures.length) process.exitCode = 1
} finally {
  await context.close()
  await browser.close()
}

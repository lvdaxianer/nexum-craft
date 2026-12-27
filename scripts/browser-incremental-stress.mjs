import { chromium } from '../frontend/node_modules/playwright/index.mjs'

const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const username = process.env.NEXUM_TEST_USERNAME ?? 'admin'
const password = process.env.NEXUM_TEST_PASSWORD
if (!password) throw new Error('NEXUM_TEST_PASSWORD is required')

const knownRunning = [
  '01a2b5c4-c6c6-7000-92ac-002ab1150511',
  '01a2b5d6-eb14-7000-b421-7fac6dc81726',
  '01a2b5d5-6bef-7000-a81d-095d0955c354',
  '01a2b5d5-76a0-7000-afba-3726c1021f60',
  '01a2b5d6-db8c-7000-8b90-4a16e72afa64',
  '01a2b5d5-adcd-7000-a255-b5cfe3109a96',
  '01a2b5d5-a2e6-7000-a585-8954cb056dd7',
  '01a2b5d5-9846-7000-b006-678626ae430f',
  '01a2b5d5-8d68-7000-939f-1f78ad61c399',
  '01a2b5d5-8190-7000-a570-194b2feabf56',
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
  await page.waitForTimeout(2_000)
  if (page.url().endsWith('/login')) throw new Error(`login did not redirect: ${page.url()}`)
}

async function bodySnapshot(page, id) {
  const body = await page.locator('body').innerText()
  const timer = body.match(/任务耗时\s+(\d{2}:\d{2}:\d{2})\s+(运行中|等待中|已完成)/)?.[0] ?? ''
  return {
    id,
    url: page.url(),
    loading: await page.getByText('正在加载聊天').count(),
    unavailable: await page.getByText('会话不可用').count(),
    chat: await page.locator('[data-testid="session-chat-pane"]').count(),
    items: await page.locator('.agent-chat-surface [data-message-id], .agent-chat-surface [data-testid="message"]').count().catch(() => 0),
    tools: (body.match(/工具调用|工具结果/g) ?? []).length,
    hasReply: /sleep\s+\d+|已启动|正在持续运行|该进程存活/.test(body),
    timer,
  }
}

async function waitReady(page, id) {
  await page.locator('nexum-chat').waitFor({ state: 'attached', timeout: 15_000 }).catch(() => {})
  await page.waitForFunction(() => !Array.from(document.querySelectorAll('[role="status"]')).some(el => el.textContent?.includes('正在加载聊天')), { timeout: 15_000 }).catch(() => {})
  await page.waitForTimeout(750)
  return bodySnapshot(page, id)
}

async function clickSession(page, id) {
  const started = Date.now()
  const row = page.locator(`.session-row[data-session-id="${id}"] .session-row__select`)
  await row.scrollIntoViewIfNeeded({ timeout: 10_000 })
  await row.click({ timeout: 10_000 })
  await page.waitForFunction(target => new URL(location.href).searchParams.get('session') === target, id, { timeout: 5_000 })
  const snapshot = await waitReady(page, id)
  return { ...snapshot, elapsedMs: Date.now() - started }
}

const browser = await chromium.launch({ headless: false, executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' })
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const page = await context.newPage()

try {
  await login(page)
  await page.goto(`${baseURL}/sessions?session=${encodeURIComponent(knownRunning[0])}`, { waitUntil: 'commit', timeout: 15_000 })
  await waitReady(page, knownRunning[0])

  const verified = []
  for (const id of knownRunning) {
    const target = `${baseURL}/sessions?session=${encodeURIComponent(id)}`
    await page.goto(target, { waitUntil: 'commit', timeout: 15_000 }).catch(() => {})
    const snapshot = await waitReady(page, id)
    const active = snapshot.loading === 0 && snapshot.unavailable === 0 && snapshot.chat === 1 && snapshot.hasReply && snapshot.timer.includes('运行中')
    console.log(JSON.stringify({ phase: 'verify', ...snapshot, active }))
    if (active) verified.push(id)
  }
  if (verified.length < 5) throw new Error(`fewer than 5 running sessions verified: ${verified.length}`)

  const levels = []
  for (let count = 5; count <= verified.length; count += 1) {
    const ids = verified.slice(0, count)
    const before = new Map()
    for (const id of ids) {
      await page.goto(`${baseURL}/sessions?session=${encodeURIComponent(id)}`, { waitUntil: 'commit', timeout: 15_000 }).catch(() => {})
      const snapshot = await waitReady(page, id)
      before.set(id, snapshot.timer)
    }
    const checks = []
    for (let round = 0; round < 2; round += 1) {
      for (const id of ids) {
        const check = await clickSession(page, id)
        checks.push({ level: count, round: round + 1, ...check })
        console.log(JSON.stringify({ phase: 'switch', level: count, round: round + 1, ...check }))
      }
    }
    const after = new Map()
    for (const id of ids) {
      await page.goto(`${baseURL}/sessions?session=${encodeURIComponent(id)}`, { waitUntil: 'commit', timeout: 15_000 }).catch(() => {})
      const snapshot = await waitReady(page, id)
      after.set(id, snapshot.timer)
    }
    const failures = checks.filter(check => check.loading !== 0 || check.unavailable !== 0 || check.chat !== 1 || !check.hasReply || !check.timer.includes('运行中'))
    const timerAdvanced = ids.filter(id => before.get(id) !== after.get(id)).length
    const latencies = checks.map(check => check.elapsedMs).sort((a, b) => a - b)
    const p95 = latencies[Math.min(latencies.length - 1, Math.ceil(latencies.length * 0.95) - 1)]
    const summary = { level: count, sessions: count, switches: checks.length, failures: failures.length, timerAdvanced, latencyMs: { min: latencies[0], p50: latencies[Math.floor(latencies.length / 2)], p95, max: latencies.at(-1) }, stable: failures.length === 0 && timerAdvanced === count }
    levels.push(summary)
    console.log(JSON.stringify({ phase: 'level-summary', ...summary }))
    if (!summary.stable) break
  }
  console.log(JSON.stringify({ phase: 'final', verified: verified.length, levels, maxStable: levels.filter(level => level.stable).at(-1)?.level ?? 0 }))
  if (levels.some(level => !level.stable)) process.exitCode = 1
} finally {
  await context.close()
  await browser.close()
}

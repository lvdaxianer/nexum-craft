import { chromium } from '../frontend/node_modules/playwright/index.mjs'

const baseURL = process.env.BASE_URL ?? 'http://localhost:11112'
const username = process.env.NEXUM_TEST_USERNAME ?? 'admin'
const password = process.env.NEXUM_TEST_PASSWORD
if (!password) throw new Error('NEXUM_TEST_PASSWORD is required')

const ids = [
  '01a2b5d6-eb14-7000-b421-7fac6dc81726',
  '01a2b5d5-6bef-7000-a81d-095d0955c354',
  '01a2b5d5-76a0-7000-afba-3726c1021f60',
  '01a2b5d6-db8c-7000-8b90-4a16e72afa64',
  '01a2b5d5-adcd-7000-a255-b5cfe3109a96',
  '01a2b5d5-a2e6-7000-a585-8954cb056dd7',
  '01a2b5d5-9846-7000-b006-678626ae430f',
  '01a2b5d5-8d68-7000-939f-1f78ad61c399',
  '01a2b5d5-8194-7000-a570-194b2feabf56',
  '01a2b63b-60f9-7000-97ee-bef63f6a8187',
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
}

async function snapshot(page, id) {
  const body = await page.locator('body').innerText({ timeout: 10_000 })
  const timer = body.match(/任务耗时\s+(\d{2}:\d{2}:\d{2})\s+(运行中|等待中|已完成)/)?.[0] ?? ''
  return {
    id,
    loading: await page.getByText('正在加载聊天').count(),
    unavailable: await page.getByText('会话不可用').count(),
    chat: await page.locator('[data-testid="session-chat-pane"]').count(),
    tools: (body.match(/工具调用|工具结果/g) ?? []).length,
    hasReply: /sleep\s+\d+|已启动|正在持续运行|该进程存活/.test(body),
    timer,
    url: page.url(),
  }
}

async function waitReady(page, id) {
  await page.waitForFunction(() => !Array.from(document.querySelectorAll('[role="status"]')).some(el => el.textContent?.includes('正在加载聊天')), { timeout: 15_000 }).catch(() => {})
  await page.waitForTimeout(750)
  return snapshot(page, id)
}

const browser = await chromium.launch({ headless: false, executablePath: '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' })
const context = await browser.newContext({ viewport: { width: 1440, height: 900 } })
const page = await context.newPage()
try {
  await login(page)
  await page.goto(`${baseURL}/sessions?session=${encodeURIComponent(ids[0])}`, { waitUntil: 'commit', timeout: 15_000 })
  await waitReady(page, ids[0])

  for (const count of [Number(process.env.COUNT ?? 7)]) {
    const selected = ids.slice(0, count)
    const checks = []
    for (let round = 0; round < 3; round += 1) {
      for (const id of selected) {
        const started = Date.now()
        const row = page.locator(`.session-row[data-session-id="${id}"] .session-row__select`)
        await row.scrollIntoViewIfNeeded({ timeout: 10_000 })
        await row.click({ timeout: 10_000 })
        await page.waitForFunction(target => new URL(location.href).searchParams.get('session') === target, id, { timeout: 5_000 })
        const value = await waitReady(page, id)
        const check = { count, round: round + 1, elapsedMs: Date.now() - started, ...value }
        checks.push(check)
        console.log(JSON.stringify(check))
      }
    }
    const failures = checks.filter(check => check.loading !== 0 || check.unavailable !== 0 || check.chat !== 1 || !check.hasReply || !check.timer.includes('运行中'))
    const summary = {
      count,
      switches: checks.length,
      failures: failures.length,
      latencyMs: {
        min: Math.min(...checks.map(check => check.elapsedMs)),
        max: Math.max(...checks.map(check => check.elapsedMs)),
        p95: [...checks].sort((a, b) => a.elapsedMs - b.elapsedMs)[Math.ceil(checks.length * 0.95) - 1].elapsedMs,
      },
      stable: failures.length === 0,
    }
    console.log(JSON.stringify({ phase: 'summary', ...summary }))
    if (!summary.stable) process.exitCode = 1
  }
} finally {
  await context.close()
  await browser.close()
}

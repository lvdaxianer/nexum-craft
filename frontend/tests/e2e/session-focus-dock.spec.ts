import { test, expect, type Page } from '@playwright/test'

const SCREENSHOT_DIR = process.env.FOCUS_SCREENSHOT_DIR || 'test-results'

function nexumEnvelope(data: unknown): string {
  return JSON.stringify({ data, meta: { protocolVersion: 'nexum.runtime.v1' } })
}

async function readCaptchaCode(page: Page): Promise<string> {
  return page.getByTestId('captcha-image').evaluate((image) => {
    const source = (image as HTMLImageElement).src
    const encodedSvg = source.split(',')[1] ?? ''
    const svg = window.atob(encodedSvg)
    return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? ''
  })
}

async function login(page: Page): Promise<void> {
  await page.goto('/login')
  await page.getByLabel('用户名').fill('admin')
  await page.getByLabel('密码').fill('demo-password')
  await expect(page.getByTestId('captcha-image')).toBeVisible()
  await page.getByLabel('验证码').fill(await readCaptchaCode(page))
  await page.getByRole('button', { name: '进入工作台' }).click()
  await expect(page).toHaveURL(/\/$/)
}

async function stubNexumProtocolRequests(page: Page): Promise<void> {
  await page.route('**/api/v1/**', async (route) => {
    const request = route.request()
    const url = new URL(request.url())
    const pathname = url.pathname
    if (!pathname.includes('/nexum')) {
      await route.continue()
      return
    }
    if (pathname.endsWith('/events')) {
      await route.fulfill({
        status: 200,
        headers: { 'content-type': 'text/event-stream; charset=utf-8', 'cache-control': 'no-cache' },
        body: 'retry: 60000\n: connected\n\n',
      })
      return
    }
    if (pathname.endsWith('/state')) {
      const match = pathname.match(/\/session\/([^/]+)\/state$/)
      const sessionId = decodeURIComponent(match?.[1] ?? 'mock-session')
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: nexumEnvelope({
          session: {
            id: sessionId, name: 'E2E 会话', directory: '/tmp/e2e', status: 'idle', mode: 'build',
            createdAt: '2026-12-26T12:00:00Z', updatedAt: '2026-12-26T12:00:00Z',
          },
          canContinue: false, canCancel: false, pendingPermissions: [], pendingQuestions: [], lastSequence: 1,
        }),
      })
      return
    }
    if (pathname.endsWith('/messages')) {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: nexumEnvelope({
          messages: [
            { index: 0, message: { role: 'user', content: 'E2E 初始历史消息' } },
            { index: 1, message: { role: 'assistant', content: '这是来自原生聊天组件的历史回复。' } },
          ],
          total: 2, hasMore: false, snapshotID: 'snap-e2e', lastSequence: 1,
        }),
      })
      return
    }
    if (pathname.includes('permission/policy')) {
      await route.fulfill({
        status: 200, contentType: 'application/json',
        body: nexumEnvelope({ rules: [] }),
      })
      return
    }
    if (pathname.includes('/skill')) {
      await route.fulfill({
        status: 200, contentType: 'application/json',
        body: nexumEnvelope([]),
      })
      return
    }
    await route.fulfill({ status: 503, contentType: 'application/json', body: JSON.stringify({ errorCode: 'MOCK_SKIP', message: 'mock skip' }) })
  })
}

function fullSessionUrl(key: string): string {
  if (key.startsWith('workspace:')) return `/workspaces/${key.slice('workspace:'.length)}/session`
  return `/sessions?session=${encodeURIComponent(key.slice('quick:'.length))}`
}

test.describe('会话监控小卡片直达完整会话页（无右侧抽屉）', () => {
  test.beforeEach(async ({ page }) => {
    await stubNexumProtocolRequests(page)
    await page.goto('/login')
    await page.evaluate(() => window.localStorage.clear())
  })

  test('小卡片停靠右下角、点击行跳转对应完整会话页且不出现抽屉，支持浏览器后退', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await login(page)
    const card = page.getByTestId('session-mini-card')
    await expect(card).toBeVisible({ timeout: 15_000 })
    await expect(card.locator('[data-testid="mini-card-group-active"]')).toBeVisible()
    expect(await card.locator('[data-testid="mini-card-group-active"] .mini-session').count()).toBeLessThanOrEqual(5)
    const listOverflow = await card.locator('.session-mini-card__list').evaluate((el) => window.getComputedStyle(el).overflowY)
    expect(['auto', 'scroll']).toContain(listOverflow)

    const box = await card.boundingBox()
    expect(box).not.toBeNull()
    expect(Math.abs(1440 - ((box?.x ?? 0) + (box?.width ?? 0)) - 16)).toBeLessThanOrEqual(1)
    expect(Math.abs(900 - ((box?.y ?? 0) + (box?.height ?? 0)) - 16)).toBeLessThanOrEqual(1)
    await expect(page.locator('aside.session-focus-drawer')).toHaveCount(0)

    const firstRow = card.locator('.mini-session').first()
    const key = (await firstRow.getAttribute('data-session-key')) ?? ''
    await firstRow.click()
    await expect.poll(() => {
      const url = new URL(page.url())
      return key.startsWith('workspace:') ? url.pathname : url.searchParams.get('session')
    }, { timeout: 15_000 }).toBe(key.startsWith('workspace:') ? `/workspaces/${key.slice(10)}/session` : key.slice(6))
    expect(page.url()).not.toContain('focusSession=')
    await expect(page.locator('aside.session-focus-drawer')).toHaveCount(0)
    await expect(card.locator(`[data-session-key="${key}"]`)).toHaveAttribute('aria-current', 'true')

    await page.goBack()
    await expect(page).toHaveURL(/\/$/)
    await expect(card).toBeVisible()
    await expect(page.locator('aside.session-focus-drawer')).toHaveCount(0)
  })

  test('旧 focusSession 链接重定向到完整会话地址，用户菜单不再提供聊天缓存上限项', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await login(page)

    await page.goto('/sessions?focusSession=quick:quick-session-1')
    await expect.poll(() => {
      const url = new URL(page.url())
      return `${url.pathname}?${url.searchParams.toString()}`
    }, { timeout: 15_000 }).toBe('/sessions?session=quick-session-1')
    await expect(page.locator('aside.session-focus-drawer')).toHaveCount(0)

    await page.goto('/projects?focusSession=workspace:workspace-main')
    await expect.poll(() => new URL(page.url()).pathname, { timeout: 15_000 }).toBe('/workspaces/workspace-main/session')
    expect(page.url()).not.toContain('focusSession=')
    await expect(page.locator('aside.session-focus-drawer')).toHaveCount(0)

    await page.getByTestId('user-menu-trigger').click()
    await expect(page.getByTestId('lang-zh')).toBeVisible()
    await expect(page.getByTestId('session-cache-preference')).toHaveCount(0)
  })

  test('小卡片「进行中 + 最近打开」双分组去重、计数正确且列表内部滚动', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await login(page)
    const card = page.getByTestId('session-mini-card')
    await expect(card.locator('[data-testid="mini-card-group-active"]')).toBeVisible({ timeout: 15_000 })

    const allCandidateKeys = [
      'workspace:workspace-main',
      'workspace:workspace-auth',
      'workspace:workspace-payment',
      'workspace:workspace-payment-retry',
      'workspace:workspace-queue',
      'quick:quick-session-1',
    ]
    const activeKeys = await card.locator('[data-testid="mini-card-group-active"] .mini-session')
      .evaluateAll((els) => els.map((el) => el.getAttribute('data-session-key') ?? ''))
    const outsideKey = allCandidateKeys.find((key) => !activeKeys.includes(key))
    expect(outsideKey).toBeTruthy()

    // 通过真实完整会话页地址打开该目标，页面会把它记入「最近打开」
    await page.goto(fullSessionUrl(outsideKey ?? ''))
    await expect.poll(() => new URL(page.url()).searchParams.has('focusSession')).toBe(false)
    await expect(page.locator('aside.session-focus-drawer')).toHaveCount(0)

    const activeGroup = card.locator('[data-testid="mini-card-group-active"]')
    const recentGroup = card.locator('[data-testid="mini-card-group-recent"]')
    await expect(recentGroup).toBeVisible()
    await expect(recentGroup.locator('.mini-session')).toHaveCount(1)
    await expect(recentGroup.locator('.mini-session').first()).toHaveAttribute('data-session-key', outsideKey ?? '')

    const renderedKeys = await card.locator('.mini-session')
      .evaluateAll((els) => els.map((el) => el.getAttribute('data-session-key') ?? ''))
    expect(new Set(renderedKeys).size).toBe(renderedKeys.length)
    expect(renderedKeys).toHaveLength(6)
    await expect(card.locator('.session-mini-card__count')).toHaveText('6')

    const metrics = await card.locator('.session-mini-card__list').evaluate((el) => ({
      overflowY: window.getComputedStyle(el).overflowY,
      clientHeight: el.clientHeight,
      scrollHeight: el.scrollHeight,
    }))
    expect(['auto', 'scroll']).toContain(metrics.overflowY)
    expect(metrics.scrollHeight).toBeGreaterThan(metrics.clientHeight)
    await page.screenshot({ path: `${SCREENSHOT_DIR}/session-focus-e2e-no-drawer-card.png` })
    await card.locator('.session-mini-card__list').evaluate((el) => { el.scrollTop = el.scrollHeight })
    await expect.poll(() => card.locator('.session-mini-card__list').evaluate((el) => el.scrollTop)).toBeGreaterThan(0)
  })

  test('窗口隐藏时多会话授权合并为一条 PWA 通知且点击跳完整会话页而非抽屉', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await login(page)
    await expect(page.getByTestId('session-mini-card')).toBeVisible({ timeout: 15_000 })

    let permissionQueryCount = 0
    await page.route(/\/permission$/, async (route) => {
      if (route.request().method() !== 'GET') {
        await route.continue()
        return
      }
      permissionQueryCount += 1
      const pathname = new URL(route.request().url()).pathname
      if (pathname.includes('/workspaces/workspace-main/')) {
        await route.fulfill({
          status: 200, contentType: 'application/json',
          body: nexumEnvelope([{ id: 'req-main-1', sessionID: 'rt-main', action: 'shell', resource: 'pwd', reason: '确认目录' }]),
        })
        return
      }
      if (pathname.includes('/workspaces/workspace-auth/')) {
        await route.fulfill({
          status: 200, contentType: 'application/json',
          body: nexumEnvelope([
            { id: 'req-auth-1', sessionID: 'rt-auth', action: 'shell', resource: 'npm test', reason: '运行测试' },
            { id: 'req-auth-2', sessionID: 'rt-auth', action: 'shell', resource: 'ls', reason: '列目录' },
          ]),
        })
        return
      }
      await route.fulfill({ status: 200, contentType: 'application/json', body: nexumEnvelope([]) })
    })

    await page.evaluate(() => {
      window.localStorage.setItem('nexum.systemNotifyEnabled', 'true')
      interface FakeRecord { title: string; body?: string; tag?: string; onclick: ((ev: Event) => void) | null }
      const records: FakeRecord[] = []
      class FakeNotification {
        static permission: NotificationPermission = 'granted'
        title: string
        body?: string
        tag?: string
        onclick: ((ev: Event) => void) | null = null
        constructor(title: string, options?: NotificationOptions) {
          this.title = title
          this.body = options?.body
          this.tag = options?.tag
          records.push(this as unknown as FakeRecord)
        }
        close(): void {}
      }
      Object.defineProperty(window, 'Notification', { configurable: true, value: FakeNotification })
      ;(window as unknown as { __permNotifications: FakeRecord[] }).__permNotifications = records
      Object.defineProperty(document, 'visibilityState', { configurable: true, value: 'hidden' })
      Object.defineProperty(document, 'hidden', { configurable: true, value: true })
      document.dispatchEvent(new Event('visibilitychange'))
    })

    const readCount = () => page.evaluate(() =>
      ((window as unknown as { __permNotifications?: unknown[] }).__permNotifications ?? []).length,
    )
    await expect.poll(readCount, { timeout: 20_000 }).toBe(1)
    await page.waitForTimeout(2_000)
    expect(await readCount()).toBe(1)
    expect(permissionQueryCount).toBeGreaterThan(0)

    await page.evaluate(() => {
      const list = (window as unknown as { __permNotifications: Array<{ onclick: ((ev: Event) => void) | null }> }).__permNotifications
      list[0]?.onclick?.({ preventDefault() {} } as unknown as Event)
    })
    await expect.poll(() => {
      const url = new URL(page.url())
      return url.pathname.endsWith('/session') || url.pathname === '/sessions'
    }).toBe(true)
    expect(page.url()).not.toContain('focusSession=')
    await expect(page.locator('aside.session-focus-drawer')).toHaveCount(0)
    await expect(page.getByTestId('session-mini-card')).toBeVisible()
    await page.screenshot({ path: `${SCREENSHOT_DIR}/permission-notify-no-drawer-page.png` })
  })
})

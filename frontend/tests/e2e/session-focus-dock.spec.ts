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
    if (pathname.endsWith('/attachment-limits')) {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: nexumEnvelope({
          maxFileBytes: 104857600,
          maxBatchBytes: 268435456,
          maxAttachments: 10,
          maxInlineImageBytes: 20971520,
        }),
      })
      return
    }
    if (pathname.endsWith('/interactions')) {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: nexumEnvelope([]),
      })
      return
    }
    if (request.method() === 'GET' && pathname.endsWith('/goals')) {
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: nexumEnvelope([]),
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

test.describe('并行会话监控小卡片与原生聊天抽屉', () => {
  test.beforeEach(async ({ page }) => {
    await stubNexumProtocolRequests(page)
    await page.goto('/login')
    await page.evaluate(() => window.localStorage.clear())
  })

  test('小卡片最多 10 条、联动靠右打开非模态抽屉并 100% 复用原生聊天且热缓存草稿不丢', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await login(page)
    const card = page.getByTestId('session-mini-card')
    await expect(card).toBeVisible({ timeout: 15_000 })
    const rows = page.locator('.mini-session')
    const rowCount = await rows.count()
    expect(rowCount).toBeGreaterThan(0)
    expect(rowCount).toBeLessThanOrEqual(10)
    await expect(card.locator('[data-testid="mini-card-group-active"]')).toBeVisible()
    expect(await card.locator('[data-testid="mini-card-group-active"] .mini-session').count()).toBeLessThanOrEqual(5)
    const listOverflow = await card.locator('.session-mini-card__list').evaluate((el) => window.getComputedStyle(el).overflowY)
    expect(['auto', 'scroll']).toContain(listOverflow)

    await page.waitForTimeout(400)
    await rows.first().click()
    const drawer = page.locator('aside.session-focus-drawer')
    await expect(drawer).toHaveClass(/is-open/)
    await expect(drawer).toHaveAttribute('aria-modal', 'false')
    await expect(drawer.locator('nexum-chat').first()).toContainText('E2E 初始历史消息', { timeout: 20_000 })

    const editor = drawer.locator('nexum-chat textarea').first()
    await expect(editor).toBeVisible({ timeout: 10_000 })
    await expect.poll(() => editor.evaluate((element) => {
      const style = window.getComputedStyle(element)
      return style.boxSizing === 'border-box' ? Number.parseFloat(style.height) : element.getBoundingClientRect().height
    }), { timeout: 5_000 }).toBeGreaterThanOrEqual(90)
    const composerHeight = await editor.evaluate((element) => {
      const style = window.getComputedStyle(element)
      return style.boxSizing === 'border-box' ? Number.parseFloat(style.height) : element.getBoundingClientRect().height
    })
    expect(composerHeight).toBeLessThanOrEqual(104)
    const chatHandle = await drawer.locator('nexum-chat').first().elementHandle()
    await page.waitForTimeout(350)

    const cardBox = await card.boundingBox()
    const drawerBox = await drawer.boundingBox()
    expect(cardBox).not.toBeNull()
    expect(drawerBox).not.toBeNull()
    const gap = (drawerBox?.x ?? 0) - ((cardBox?.x ?? 0) + (cardBox?.width ?? 0))
    expect(gap).toBeGreaterThanOrEqual(11)
    expect(gap).toBeLessThanOrEqual(13)
    expect(Math.abs(((drawerBox?.y ?? 0) + (drawerBox?.height ?? 0)) - ((cardBox?.y ?? 0) + (cardBox?.height ?? 0)))).toBeLessThanOrEqual(1.5)

    const draft = '顺手确认只读库，不要碰主库（E2E 草稿）'
    await editor.fill(draft)
    await page.screenshot({ path: `${SCREENSHOT_DIR}/session-focus-e2e-open-1440.png` })

    await page.getByTestId('close-focus-drawer').click()
    await expect(drawer).not.toHaveClass(/is-open/)
    expect(page.url()).not.toContain('focusSession=')
    await expect.poll(async () => {
      const box = await card.boundingBox()
      const viewport = page.viewportSize()
      return box && viewport ? Math.round(viewport.width - (box.x + box.width)) : -1
    }, { timeout: 3000 }).toBe(16)

    await rows.first().click()
    await expect(drawer).toHaveClass(/is-open/)
    await expect(drawer.locator('nexum-chat textarea').first()).toHaveValue(draft)
    if (chatHandle) {
      const sameNode = await page.evaluate(([before, after]) => before === after, [
        chatHandle, (await drawer.locator('nexum-chat').first().elementHandle())!,
      ])
      expect(sameNode).toBe(true)
    }

    if ((await rows.count()) >= 2) {
      await rows.nth(1).click()
      await expect(drawer).toHaveClass(/is-open/)
      await rows.first().click()
      await expect(drawer.locator('nexum-chat textarea').first()).toHaveValue(draft)
    }

    await page.setViewportSize({ width: 1920, height: 1080 })
    await page.waitForTimeout(200)
    const wideBox = await drawer.boundingBox()
    expect(wideBox && (wideBox.width ?? 0) < 900).toBeTruthy()
    await page.screenshot({ path: `${SCREENSHOT_DIR}/session-focus-e2e-open-1920.png` })
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
  })

  test('URL focusSession 支持浏览器后退关闭抽屉，用户菜单可配置聊天缓存上限', async ({ page }) => {
    await login(page)
    const firstRow = page.locator('.mini-session').first()
    await expect(firstRow).toBeVisible({ timeout: 15_000 })
    await firstRow.click()
    await expect(page.locator('aside.session-focus-drawer')).toHaveClass(/is-open/)
    expect(page.url()).toContain('focusSession=')

    await page.goBack()
    await expect(page.locator('aside.session-focus-drawer')).not.toHaveClass(/is-open/)

    await page.getByTestId('user-menu-trigger').click()
    const preference = page.getByTestId('session-cache-preference')
    await expect(preference).toBeVisible()
    const input = preference.locator('input').first()
    await input.fill('5')
    await input.press('Enter')
    await expect.poll(() => page.evaluate(() => window.localStorage.getItem('nexum.sessionFocus.cacheLimit'))).toBe('5')
  })

  test('小卡片同时展示进行中最多 5 条与最近打开、跨组不重复且列表内部可滚动', async ({ page }) => {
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
    expect(activeKeys.length).toBeLessThanOrEqual(5)
    const outsideKey = allCandidateKeys.find((key) => !activeKeys.includes(key))
    expect(outsideKey).toBeTruthy()

    await page.goto(`/?focusSession=${encodeURIComponent(outsideKey ?? '')}`)
    await expect(page.locator('aside.session-focus-drawer')).toHaveClass(/is-open/)
    await page.getByTestId('close-focus-drawer').click()
    await expect(page.locator('aside.session-focus-drawer')).not.toHaveClass(/is-open/)

    const activeGroup = card.locator('[data-testid="mini-card-group-active"]')
    const recentGroup = card.locator('[data-testid="mini-card-group-recent"]')
    await expect(recentGroup).toBeVisible()
    await expect(recentGroup.locator('.mini-session')).toHaveCount(1)
    await expect(recentGroup).toContainText(outsideKey?.startsWith('quick:') ? '快速会话：接口梳理' : '')
    await expect.poll(() => activeGroup.locator('.mini-session').count()).toBeLessThanOrEqual(5)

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
    await page.screenshot({ path: `${SCREENSHOT_DIR}/session-focus-e2e-groups-before-scroll.png` })
    await card.locator('.session-mini-card__list').evaluate((el) => { el.scrollTop = el.scrollHeight })
    await expect.poll(() => card.locator('.session-mini-card__list').evaluate((el) => el.scrollTop)).toBeGreaterThan(0)
  })

  test('窗口隐藏时多会话授权请求经补偿与防抖只发一条 PWA 通知且点击打开原生会话抽屉', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await login(page)
    await expect(page.getByTestId('session-mini-card')).toBeVisible({ timeout: 15_000 })

    // 拦截补偿查询 GET .../permission：两个工作区会话合计 3 个待授权请求，其余会话返回空列表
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

    // 开启既有系统通知开关，替换 window.Notification 为可记录实例并模拟窗口隐藏
    await page.evaluate(() => {
      window.localStorage.setItem('nexum.systemNotifyEnabled', 'true')
      interface FakeRecord {
        title: string; body?: string; tag?: string; onclick: ((ev: Event) => void) | null
      }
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

    const readNotifications = () => page.evaluate(() =>
      ((window as unknown as { __permNotifications: Array<{ title: string; body?: string; tag?: string }> }).__permNotifications ?? [])
        .map((item) => ({ title: item.title, body: item.body, tag: item.tag })),
    )
    await expect.poll(async () => (await readNotifications()).length, { timeout: 20_000 }).toBe(1)
    const notifications = await readNotifications()
    expect(notifications[0]?.tag).toBe('nexum-permission-confirmation')
    expect(notifications[0]?.title).toContain('3')
    expect(permissionQueryCount).toBeGreaterThan(0)

    // 再等待一段时间确认补偿重复返回相同 pending 不会重复弹通知
    await page.waitForTimeout(2_500)
    expect((await readNotifications()).length).toBe(1)

    // 触发通知点击：聚焦窗口并通过 focusSession 打开首个待授权会话的原生聊天抽屉
    await page.evaluate(() => {
      const list = (window as unknown as { __permNotifications: Array<{ onclick: ((ev: Event) => void) | null }> }).__permNotifications
      list[0]?.onclick?.({ preventDefault() {} } as unknown as Event)
    })
    const drawer = page.locator('aside.session-focus-drawer')
    await expect(drawer).toHaveClass(/is-open/)
    await expect.poll(() => new URL(page.url()).searchParams.get('focusSession')).not.toBeNull()
    await expect(drawer.locator('nexum-chat').first()).toBeVisible({ timeout: 15_000 })
    await page.screenshot({ path: `${SCREENSHOT_DIR}/permission-notify-e2e-opened-drawer.png` })
  })
})

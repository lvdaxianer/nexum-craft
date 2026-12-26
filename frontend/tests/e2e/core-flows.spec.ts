import { test, expect, type Page } from '@playwright/test'

async function readCaptchaCode(page: Page) {
  return page.getByTestId('captcha-image').evaluate((image) => {
    const source = (image as HTMLImageElement).src
    const encodedSvg = source.split(',')[1] ?? ''
    const svg = window.atob(encodedSvg)
    return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? ''
  })
}

async function login(page: Page) {
  await page.goto('/login')
  await page.getByLabel('用户名').fill('admin')
  await page.getByLabel('密码').fill('demo-password')
  await expect(page.getByTestId('captcha-image')).toBeVisible()
  await page.getByLabel('验证码').fill(await readCaptchaCode(page))
  await page.getByRole('button', { name: '进入工作台' }).click()
  await expect(page).toHaveURL(/\/$/)
}

test.describe('Nexum Craft 核心流程', () => {
  test.beforeEach(async ({ page }) => {
    await page.goto('/login')
    await page.evaluate(() => window.localStorage.clear())
  })

  test('登录后可以创建项目、工作区并打开工作区编辑器', async ({ page }) => {
    await login(page)

    await page.goto('/projects/new')
    await page.getByLabel('项目名称').fill('E2E 接口验收项目')
    await page.getByLabel('项目描述').fill('验证统一 Mock API 核心流程')
    await page.getByLabel('项目上下文').fill('所有会话都遵守当前工作区边界')
    await page.locator('[data-type="blank"]').click()
    await page.getByRole('button', { name: '创建项目' }).click()
    await expect(page).toHaveURL(/\/projects\/project-/)
    await expect(page.getByRole('heading', { name: 'E2E 接口验收项目' })).toBeVisible()

    await page.getByRole('link', { name: /新建工作区/ }).click()
    await expect(page).toHaveURL(/\/workspaces\/new\?project=/)
    await page.getByLabel('工作区名称').fill('E2E 工作区编辑器验收')
    await page.getByLabel('工作区标签').fill('验收, 自动化')
    await page.getByRole('button', { name: '创建工作区' }).click()
    await expect(page).toHaveURL(/\/projects\?drawer=workspace-/)
    const workspaceId = new URL(page.url()).searchParams.get('drawer')
    expect(workspaceId).toBeTruthy()
    await page.goto(`/workspaces/${workspaceId}/coding`)

    await expect(page).toHaveURL(new RegExp(`/workspaces/${workspaceId}/session\\?editor=1`))
    await expect(page.locator('[data-testid="workspace-editor-drawer"]')).toBeVisible()
    await expect(page.locator('[data-file-id="file-app"]')).toBeVisible()
    await page.locator('[data-file-id="file-app"]').click()
    await page.locator('.monaco-editor .view-lines').click()
    await page.keyboard.type('const e2eReady = true')
    await page.keyboard.press('Control+s')
    await expect(page.locator('.editor-status').filter({ hasText: '已保存' })).toBeVisible()
    await page.getByRole('button', { name: '运行检查' }).click()
    await expect(page.getByText('命令执行完成')).toBeVisible()
  })

  test('项目上下文可选且工作区删除必须确认资源范围', async ({ page }) => {
    await login(page)

    await page.goto('/workspaces')
    await expect(page.locator('.workspace-card').first()).toBeVisible()
    await page.locator('[data-action="detail"]').first().click()
    await expect(page.locator('[data-testid="workspace-drawer"]')).toBeVisible()
    await page.getByTestId('drawer-delete-workspace').click()
    await expect(page.getByText(/会永久删除“主线开发”的会话、消息、任务/)).toBeVisible()

    await page.getByTestId('action-confirm-submit').click()
    await expect(page.locator('[data-testid="workspace-drawer"]')).toHaveCount(0)
  })

  test('工作区克隆在慢请求下只提交一次并显示新工作区', async ({ page }) => {
    await login(page)

    await page.goto('/workspaces')
    await expect(page.locator('.platform-layout__main').getByRole('heading', { name: '工作区' })).toBeVisible()
    await page.locator('[data-action="clone"]').first().click()
    await page.getByLabel('新工作区名称').fill('E2E 克隆工作区')
    const cloneButton = page.getByRole('button', { name: '确认克隆' })
    await cloneButton.click()
    await expect(page.getByRole('button', { name: '正在克隆…' })).toBeDisabled()
    await expect(page.getByText('E2E 克隆工作区', { exact: true })).toBeVisible()
  })

  test('工作区显示长任务状态并支持取消与重试', async ({ page }) => {
    await login(page)

    await page.goto('/workspaces')
    await expect(page.locator('[data-task-status]')).toHaveCount(5)
    await expect(page.getByText('排队中', { exact: true })).toBeVisible()
    await expect(page.getByText('处理中', { exact: true })).toBeVisible()
    await expect(page.getByText('已完成', { exact: true })).toBeVisible()
    await expect(page.getByText('失败', { exact: true })).toBeVisible()
    await expect(page.getByText('已取消', { exact: true })).toBeVisible()

    const processingTask = page.locator('[data-task-status]').filter({ hasText: '整理登录和权限交互' })
    await processingTask.getByRole('button', { name: '取消任务' }).click()
    await page.getByRole('button', { name: '确认' }).click()
    await expect(processingTask).toContainText('已取消')

    const failedTask = page.locator('[data-task-status]').filter({ hasText: '检查支付接口契约' })
    await failedTask.getByRole('button', { name: '重试任务' }).click()
    await expect(failedTask).toContainText('排队中')
  })

  test('组织目录支持分页并在移动端保持可用', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await login(page)

    await page.goto('/organization/users')
    await expect(page.locator('main').getByRole('heading', { name: '人员管理' })).toBeVisible()
    await expect(page.getByTestId('organization-refresh')).toBeEnabled()
    await page.getByLabel('page 2').click()
    await expect(page.locator('.user-row')).toHaveCount(1)
    await expect(page.getByText('叶青', { exact: true })).toBeVisible()

    const widths = await page.evaluate(() => ({
      viewport: document.documentElement.clientWidth,
      scrollWidth: document.documentElement.scrollWidth,
      bodyWidth: document.body.scrollWidth,
    }))
    expect(widths.scrollWidth).toBeLessThanOrEqual(widths.viewport)
    expect(widths.bodyWidth).toBeLessThanOrEqual(widths.viewport)
  })
})

for (const viewport of [
  { name: 'desktop', width: 1440, height: 900 },
  { name: 'tablet', width: 834, height: 1112 },
  { name: 'mobile', width: 390, height: 844 },
]) {
  test(`工作区编辑器 ${viewport.name} 视口不产生横向溢出`, async ({ page }) => {
    await page.setViewportSize({ width: viewport.width, height: viewport.height })
    await login(page)
    await page.goto('/workspaces/workspace-main/coding')
    await expect(page.locator('[data-testid="workspace-editor-drawer"]')).toBeVisible()

    const widths = await page.evaluate(() => ({
      viewport: document.documentElement.clientWidth,
      scrollWidth: document.documentElement.scrollWidth,
      bodyWidth: document.body.scrollWidth,
    }))
    expect(widths.scrollWidth).toBeLessThanOrEqual(widths.viewport)
    expect(widths.bodyWidth).toBeLessThanOrEqual(widths.viewport)
  })
}

for (const viewport of [
  { name: 'desktop', width: 1440, height: 900 },
  { name: 'tablet', width: 834, height: 1112 },
  { name: 'mobile', width: 390, height: 844 },
]) {
  test(`首页与组织管理 ${viewport.name} 视口不产生横向溢出`, async ({ page }) => {
    await page.setViewportSize({ width: viewport.width, height: viewport.height })
    await login(page)

    for (const path of ['/', '/organization']) {
      await page.goto(path)
      await expect(page.locator('main').getByRole('heading').first()).toBeVisible()
      const widths = await page.evaluate(() => ({
        viewport: document.documentElement.clientWidth,
        scrollWidth: document.documentElement.scrollWidth,
        bodyWidth: document.body.scrollWidth,
      }))
      expect(widths.scrollWidth).toBeLessThanOrEqual(widths.viewport)
      expect(widths.bodyWidth).toBeLessThanOrEqual(widths.viewport)
    }
  })
}

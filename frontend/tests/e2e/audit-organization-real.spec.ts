import { expect, test, type Page } from '@playwright/test'

async function readCaptchaCode(page: Page) {
  return page.getByTestId('captcha-image').evaluate((image) => {
    const encodedSvg = (image as HTMLImageElement).src.split(',')[1] ?? ''
    const svg = window.atob(encodedSvg)
    return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? ''
  })
}

async function login(page: Page) {
  await page.goto('/login')
  await page.getByLabel('用户名').fill('admin')
  await page.getByLabel('密码').fill('Thing@123456')
  await expect(page.getByTestId('captcha-image')).toBeVisible()
  await page.getByLabel('验证码').fill(await readCaptchaCode(page))
  await page.getByRole('button', { name: '进入工作台' }).click()
  await expect(page).toHaveURL(/\/$/)
}

test('真实 API 页面加载审计与组织目录', async ({ page }) => {
  await login(page)

  await page.goto('/audit')
  await expect(page.locator('main').getByRole('heading', { name: '审计记录' })).toBeVisible()
  await expect(page.getByText(/共 \d+ 条记录/)).toBeVisible()
  await expect(page.getByText('参数校验失败')).toHaveCount(0)

  const auditRow = page.locator('[data-audit-id]').first()
  if (await auditRow.count()) {
    await auditRow.click()
    await expect(page.getByRole('heading', { name: '操作详情' })).toBeVisible()
  }

  await page.goto('/audit/token-usage')
  await expect(page.locator('main').getByRole('heading', { name: 'Token 排行榜' })).toBeVisible()
  await expect(page.getByText('当前用户消耗')).toBeVisible()
  await expect(page.getByText('项目消耗排行')).toBeVisible()
  await expect(page.getByText('参数校验失败')).toHaveCount(0)
  await expect(page.getByText('服务暂时不可用')).toHaveCount(0)

  for (const [path, heading] of [
    ['/organization/departments', '组织管理'],
    ['/organization/users', '人员管理'],
    ['/organization/roles', '角色管理'],
  ] as const) {
    await page.goto(path)
    await expect(page.locator('main').getByRole('heading', { name: heading })).toBeVisible()
    await expect(page.getByText('参数校验失败')).toHaveCount(0)
    await expect(page.getByText('服务暂时不可用')).toHaveCount(0)
  }
})

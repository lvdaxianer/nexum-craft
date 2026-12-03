import { expect, test, type Page } from '@playwright/test'

async function readCaptchaCode(page: Page) {
  return page.getByTestId('captcha-image').evaluate((image) => {
    const source = (image as HTMLImageElement).src
    const encodedSvg = source.split(',')[1] ?? ''
    const svg = window.atob(encodedSvg)
    return svg.match(/<text[^>]*>([^<]+)<\/text>/)?.[1] ?? ''
  })
}

test('真实 Spring Boot 登录和退出会话', async ({ page }) => {
  await page.goto('/login')
  await page.getByLabel('用户名').fill('admin')
  await page.getByLabel('密码').fill('NexumDemo#2026!')
  await expect(page.getByTestId('captcha-image')).toBeVisible()
  await page.getByLabel('验证码').fill(await readCaptchaCode(page))
  await page.getByRole('button', { name: '进入工作台' }).click()

  await expect(page).toHaveURL(/\/$/)
  await expect(page.locator('#dashboard-title')).toBeVisible()
  await expect(page.locator('.header-user__meta strong')).toHaveText('平台管理员')

  await page.evaluate(() => window.localStorage.clear())
  await page.reload()
  await expect(page).toHaveURL(/\/$/)
  await expect(page.locator('#dashboard-title')).toBeVisible()

  await page.getByTestId('logout-trigger').click()
  await expect(page.getByTestId('logout-confirmation')).toContainText('确定要退出当前账号吗？')
  await page.getByTestId('logout-cancel').click()
  await expect(page).toHaveURL(/\/$/)
  await expect(page.locator('#dashboard-title')).toBeVisible()

  await page.getByTestId('logout-trigger').click()
  await page.getByTestId('logout-confirm').click()
  await expect(page).toHaveURL(/\/login$/)
  await expect(page.getByRole('heading', { name: '登录 Nexum Craft' })).toBeVisible()

  const refreshStatus = await page.evaluate(async () => {
    const response = await fetch('/api/v1/auth/refresh', { method: 'POST', credentials: 'include' })
    return response.status
  })
  expect(refreshStatus).toBe(401)

  await page.goto('/')
  await expect(page).toHaveURL(/\/login$/)
})

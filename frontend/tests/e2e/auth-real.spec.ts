import { expect, test, type Page } from '@playwright/test'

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
  await page.getByLabel('密码').fill('Thing@123456')
  await expect(page.getByTestId('captcha-image')).toBeVisible()
  await page.getByLabel('验证码').fill(await readCaptchaCode(page))
  await page.getByRole('button', { name: '进入工作台' }).click()
  await expect(page).toHaveURL(/\/$/)
}

test('真实 Spring Boot 登录和退出会话', async ({ page }) => {
  await login(page)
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
  await expect(page.getByRole('heading', { name: '登录云工位' })).toBeVisible()

  const refreshStatus = await page.evaluate(async () => {
    const response = await fetch('/api/v1/auth/refresh', { method: 'POST', credentials: 'include' })
    return response.status
  })
  expect(refreshStatus).toBe(401)

  await page.goto('/')
  await expect(page).toHaveURL(/\/login$/)
})

test('受保护请求发现会话失效后回到登录页', async ({ page }) => {
  let authorization = ''
  page.on('request', (request) => {
    authorization = request.headers().authorization ?? authorization
  })
  await login(page)

  const revokeStatus = await page.evaluate(async (requestAuthorization) => {
    const response = await fetch('/api/v1/auth/logout', {
      method: 'POST',
      credentials: 'include',
      headers: { Authorization: requestAuthorization },
    })
    return response.status
  }, authorization)
  expect(revokeStatus).toBe(204)

  await page.goto('/organization/users')

  await expect(page).toHaveURL(/\/login$/)
  await expect(page.getByRole('heading', { name: '登录云工位' })).toBeVisible()
})

test('真实 Spring Boot 模型管理页面完成 CRUD 与默认切换', async ({ page }) => {
  await login(page)
  await page.goto('/marketplace/model')
  await expect(page.locator('h2').filter({ hasText: '模型广场' })).toBeVisible()

  const modelName = `浏览器联调模型-${Date.now()}`
  const modelIdentifier = `browser-model-${Date.now()}`
  await page.getByTestId('model-create-button').click()
  const form = page.getByTestId('model-form')
  await form.locator('input').nth(0).fill(modelName)
  await form.locator('input').nth(1).fill(modelIdentifier)
  await form.locator('textarea').fill('浏览器真实 HTTP 联调模型')
  await form.getByRole('button', { name: '保存模型' }).click()
  await expect(page.getByText(modelName)).toBeVisible()

  const firstCard = page.locator('.model-card').filter({ hasText: modelName })
  await firstCard.getByTestId('model-edit-button').click()
  await expect(page.getByText('编辑模型')).toBeVisible()
  await page.getByTestId('model-form').locator('input').nth(0).fill(`${modelName}-已更新`)
  await page.getByTestId('model-form').getByRole('button', { name: '保存模型' }).click()
  await expect(page.getByText(`${modelName}-已更新`)).toBeVisible()

  const updatedCard = page.locator('.model-card').filter({ hasText: `${modelName}-已更新` })
  await updatedCard.getByTestId('model-default-button').click()
  await expect(updatedCard).toContainText('当前默认')

  const secondModelName = `浏览器删除模型-${Date.now()}`
  await page.getByTestId('model-create-button').click()
  const secondForm = page.getByTestId('model-form')
  await secondForm.locator('input').nth(0).fill(secondModelName)
  await secondForm.locator('input').nth(1).fill(`browser-delete-${Date.now()}`)
  await secondForm.getByRole('button', { name: '保存模型' }).click()
  await expect(page.getByText(secondModelName)).toBeVisible()

  const secondCard = page.locator('.model-card').filter({ hasText: secondModelName })
  await secondCard.getByTestId('model-default-button').click()
  await expect(secondCard).toContainText('当前默认')
  await updatedCard.getByTestId('model-delete-button').click()
  const confirmation = page.locator('.resource-confirm-dialog')
  await expect(confirmation).toBeVisible()
  await confirmation.getByRole('button', { name: '确认' }).click()
  await expect(confirmation).not.toBeVisible()
  await expect(page.locator('.model-card').filter({ hasText: `${modelName}-已更新` })).toHaveCount(0)
})

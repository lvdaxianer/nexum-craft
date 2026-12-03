import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import LoginPage from './LoginPage.vue'

describe('LoginPage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('renders the local account login form', () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/login', component: LoginPage }],
    })
    const wrapper = mount(LoginPage, {
      global: {
        plugins: [createPinia(), router],
      },
    })

    expect(wrapper.get('h1').text()).toBe('登录 Nexum Craft')
    expect(wrapper.get('input[name="username"]').attributes('placeholder')).toContain('用户名')
    expect(wrapper.get('input[name="password"]').attributes('placeholder')).toContain('密码')
    expect((wrapper.get('input[name="password"]').element as HTMLInputElement).value).toBe('Thing@123456')
    expect(wrapper.get('input[name="captchaCode"]').attributes('placeholder')).toContain('验证码')
    expect(wrapper.get('.remember-me').text()).toContain('记住我（7天内免登录）')
    expect((wrapper.get('.remember-me input[type="checkbox"]').element as HTMLInputElement).checked).toBe(false)
    expect(wrapper.get('button[type="submit"]').text()).toContain('进入工作台')
  })

  it('loads a captcha image and supports refreshing it', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/login', component: LoginPage }],
    })
    const wrapper = mount(LoginPage, {
      global: {
        plugins: [createPinia(), router],
      },
    })

    await vi.waitFor(() => expect(wrapper.get('[data-testid="captcha-image"]').attributes('src')).toContain('data:image/svg+xml'))
    await wrapper.get('[data-testid="captcha-refresh"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[data-testid="captcha-refresh"]').text()).toContain('换一张'))

    expect(wrapper.get('[data-testid="captcha-image"]').attributes('alt')).toContain('登录验证码')
  })

  it('shows the login error and refreshes the captcha after an invalid answer', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/login', name: 'login', component: LoginPage },
        { path: '/', name: 'dashboard', component: { template: '<div>dashboard</div>' } },
      ],
    })
    const wrapper = mount(LoginPage, {
      global: {
        plugins: [createPinia(), router],
      },
    })

    await vi.waitFor(() => expect(wrapper.find('[data-testid="captcha-image"]').exists()).toBe(true))
    await wrapper.get('input[name="password"]').setValue('demo-password')
    await wrapper.get('input[name="captchaCode"]').setValue('WRONG')
    await wrapper.get('form').trigger('submit')

    await vi.waitFor(() => expect(wrapper.get('.login-form__error').text()).toContain('验证码无效'))
    await vi.waitFor(() => expect(wrapper.get('[data-testid="captcha-refresh"]').text()).toContain('换一张'))
  })
})

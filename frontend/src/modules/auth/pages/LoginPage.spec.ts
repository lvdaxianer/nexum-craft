import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import LoginPage from './LoginPage.vue'

describe('LoginPage', () => {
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
    expect(wrapper.get('button[type="submit"]').text()).toContain('进入工作台')
  })
})

import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { setLocale } from '@/i18n'
import AppHeader from './AppHeader.vue'

async function mountHeader() {
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { name: 'dashboard', path: '/', component: { template: '<div />' } },
      { name: 'login', path: '/login', component: { template: '<div />' } },
      { name: 'account-git-credentials', path: '/account/git-credentials', component: { template: '<div />' } },
    ],
  })
  await router.push('/')
  await router.isReady()

  const authStore = useAuthStore(pinia)
  authStore.currentUser = {
    id: 'user-1',
    name: '平台管理员',
    username: 'admin',
    roleName: '平台管理员',
    departmentName: '平台运营',
    permissionCodes: ['menu:dashboard'],
  }
  const wrapper = mount(AppHeader, { global: { plugins: [pinia, router] } })

  return { authStore, router, wrapper }
}

describe('AppHeader', () => {
  beforeEach(() => {
    setLocale('zh')
  })

  it('opens the user menu only on explicit click, not hover', async () => {
    const { wrapper } = await mountHeader()
    await flushPromises()
    const trigger = wrapper.get('[data-testid="user-menu-trigger"]')
    const menuShown = () => (wrapper.get('.header-user-popover').element as HTMLElement).style.display !== 'none'
    expect(menuShown()).toBe(false)

    await trigger.trigger('mouseenter')
    await new Promise((resolve) => setTimeout(resolve, 30))
    await flushPromises()
    expect(menuShown()).toBe(false)

    const pressTrigger = async () => {
      const el = trigger.element as HTMLButtonElement
      el.dispatchEvent(new MouseEvent('pointerdown', { bubbles: true, cancelable: true }))
      el.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }))
      await flushPromises()
    }

    await pressTrigger()
    expect(menuShown()).toBe(true)
    await pressTrigger()
    expect(menuShown()).toBe(false)

    await pressTrigger()
    expect(menuShown()).toBe(true)
    document.body.dispatchEvent(new MouseEvent('pointerdown', { bubbles: true }))
    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushPromises()
    expect(menuShown()).toBe(false)
    wrapper.unmount()
  })

  it('switches the interface language from the user menu', async () => {
    const { wrapper } = await mountHeader()

    await wrapper.get('[data-testid="user-menu-trigger"]').trigger('click')
    await wrapper.get('[data-testid="lang-en"]').trigger('click')

    expect(wrapper.text()).toContain('Dashboard')
    expect(wrapper.text()).toContain('Language')

    await wrapper.get('[data-testid="lang-zh"]').trigger('click')
    expect(wrapper.text()).toContain('工作台')
  })

  it('exposes account capabilities from the user menu', async () => {
    const { wrapper, router } = await mountHeader()
    await wrapper.get('[data-testid="user-menu-trigger"]').trigger('click')
    await wrapper.get('[data-testid="git-credentials-link"]').trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/account/git-credentials')
  })

  it('requires confirmation and keeps the session when logout is cancelled', async () => {
    const { authStore, router, wrapper } = await mountHeader()
    const logout = vi.spyOn(authStore, 'logout')

    await wrapper.get('[data-testid="user-menu-trigger"]').trigger('click')
    await wrapper.get('.logout-button').trigger('click')

    expect(wrapper.text()).toContain('退出后需要重新登录才能继续使用工作台。')
    expect(wrapper.get('.logout-button').attributes('aria-expanded')).toBe('true')
    expect(wrapper.find('.el-overlay').exists()).toBe(false)
    await wrapper.get('[data-testid="action-confirm-cancel"]').trigger('click')

    expect(logout).not.toHaveBeenCalled()
    expect(router.currentRoute.value.name).toBe('dashboard')
    expect(authStore.isAuthenticated).toBe(true)
  })

  it('logs out and navigates to login only after confirmation', async () => {
    const { authStore, router, wrapper } = await mountHeader()
    const logout = vi.spyOn(authStore, 'logout').mockResolvedValue()

    await wrapper.get('[data-testid="user-menu-trigger"]').trigger('click')
    await wrapper.get('[data-testid="logout-trigger"]').trigger('click')
    await wrapper.get('[data-testid="action-confirm-submit"]').trigger('click')
    await flushPromises()

    expect(logout).toHaveBeenCalledOnce()
    expect(router.currentRoute.value.name).toBe('login')
  })
})

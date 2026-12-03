import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it, vi } from 'vitest'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import AppHeader from './AppHeader.vue'

async function mountHeader() {
  const pinia = createPinia()
  setActivePinia(pinia)
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { name: 'dashboard', path: '/', component: { template: '<div />' } },
      { name: 'login', path: '/login', component: { template: '<div />' } },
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
  }
  const wrapper = mount(AppHeader, { global: { plugins: [pinia, router] } })

  return { authStore, router, wrapper }
}

describe('AppHeader', () => {
  it('requires confirmation and keeps the session when logout is cancelled', async () => {
    const { authStore, router, wrapper } = await mountHeader()
    const logout = vi.spyOn(authStore, 'logout')

    await wrapper.get('.logout-button').trigger('click')

    expect(wrapper.get('[data-testid="logout-confirmation"]').text()).toContain('确定要退出当前账号吗？')
    await wrapper.get('[data-testid="logout-cancel"]').trigger('click')

    expect(logout).not.toHaveBeenCalled()
    expect(router.currentRoute.value.name).toBe('dashboard')
    expect(authStore.isAuthenticated).toBe(true)
  })

  it('logs out and navigates to login only after confirmation', async () => {
    const { authStore, router, wrapper } = await mountHeader()
    const logout = vi.spyOn(authStore, 'logout').mockResolvedValue()

    await wrapper.get('[data-testid="logout-trigger"]').trigger('click')
    await wrapper.get('[data-testid="logout-confirm"]').trigger('click')
    await flushPromises()

    expect(logout).toHaveBeenCalledOnce()
    expect(router.currentRoute.value.name).toBe('login')
  })
})

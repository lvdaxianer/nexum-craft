import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { describe, expect, it, vi } from 'vitest'
import { RouterLinkStub } from '@vue/test-utils'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { ALL_MENU_PERMISSION_CODES } from '@/modules/auth/menu-permissions'
import { useSessionMonitorStore } from '@/modules/session-focus/monitor.store'
import ProjectListPage from '@/modules/project/pages/ProjectListPage.vue'
import { createMemoryHistory, createRouter, RouterView } from 'vue-router'
import PlatformLayout from './PlatformLayout.vue'

describe('PlatformLayout', () => {
  it('renders the primary platform navigation', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: PlatformLayout }],
    })
    await router.push('/')
    await router.isReady()

    const pinia = createPinia()
    setActivePinia(pinia)
    const authStore = useAuthStore(pinia)
    authStore.currentUser = {
      id: 'user-layout',
      name: '平台管理员',
      username: 'admin',
      roleName: '平台管理员',
      departmentName: '研发中心',
      permissionCodes: [...ALL_MENU_PERMISSION_CODES],
    }

    const wrapper = mount(PlatformLayout, {
      global: {
        plugins: [pinia, router],
        stubs: {
          RouterLink: RouterLinkStub,
          RouterView: true,
          SessionFocusDock: true,
        },
      },
    })

    expect(wrapper.text()).toContain('项目')
    expect(wrapper.text()).toContain('组织管理')
    expect(wrapper.text()).toContain('资源广场')
  })

  it('enters the project page with one monitor lifecycle and independent project requests', async () => {
    resetMockApi()
    mockApiControl.setDelay(0)
    const requestSpy = vi.spyOn(mockApiTransport, 'request')
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{
        path: '/',
        component: PlatformLayout,
        children: [{ path: 'projects', name: 'projects', component: ProjectListPage }],
      }],
    })
    await router.push('/projects')
    await router.isReady()

    const pinia = createPinia()
    setActivePinia(pinia)
    const authStore = useAuthStore(pinia)
    authStore.currentUser = {
      id: 'user-layout-projects',
      name: '平台管理员',
      username: 'admin',
      roleName: '平台管理员',
      departmentName: '研发中心',
      permissionCodes: [...ALL_MENU_PERMISSION_CODES],
    }
    const monitorStore = useSessionMonitorStore(pinia)
    const startSpy = vi.spyOn(monitorStore, 'start')
    const stopSpy = vi.spyOn(monitorStore, 'stop')

    const wrapper = mount({ components: { RouterView }, template: '<RouterView />' }, {
      global: {
        plugins: [pinia, router],
        stubs: {
          RouterLink: RouterLinkStub,
          SessionRuntimeHost: true,
        },
      },
    })

    await vi.waitFor(() => expect(requestSpy.mock.calls.filter(([request]) => request.path === '/projects')).toHaveLength(1))
    await vi.waitFor(() => expect(requestSpy.mock.calls.filter(([request]) => request.path === '/projects/summary')).toHaveLength(1))
    await flushPromises()

    expect(startSpy).toHaveBeenCalledTimes(1)
    expect(wrapper.findAll('.project-card')).toHaveLength(3)
    wrapper.unmount()
    expect(stopSpy).toHaveBeenCalledTimes(1)
  })
})

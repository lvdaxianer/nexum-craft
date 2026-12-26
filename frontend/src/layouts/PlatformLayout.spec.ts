import { mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import { RouterLinkStub } from '@vue/test-utils'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { ALL_MENU_PERMISSION_CODES } from '@/modules/auth/menu-permissions'
import { createMemoryHistory, createRouter } from 'vue-router'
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
})

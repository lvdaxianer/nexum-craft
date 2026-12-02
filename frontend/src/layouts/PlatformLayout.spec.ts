import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import { RouterLinkStub } from '@vue/test-utils'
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

    const wrapper = mount(PlatformLayout, {
      global: {
        plugins: [createPinia(), router],
        stubs: {
          RouterLink: RouterLinkStub,
          RouterView: true,
        },
      },
    })

    expect(wrapper.text()).toContain('项目')
    expect(wrapper.text()).toContain('组织管理')
    expect(wrapper.text()).toContain('资源广场')
  })
})

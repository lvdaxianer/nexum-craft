import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import PlatformSettingsPage from './PlatformSettingsPage.vue'

describe('PlatformSettingsPage', () => {
  it('shows platform root, runtime, quota settings and saves changes', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/settings', component: PlatformSettingsPage }],
    })
    await router.push('/settings')
    await router.isReady()

    const wrapper = mount(PlatformSettingsPage, { global: { plugins: [createPinia(), router] } })

    expect(wrapper.get('h1').text()).toBe('平台设置')
    expect(wrapper.text()).toContain('平台根目录')
    expect(wrapper.text()).toContain('运行环境')
    expect(wrapper.text()).toContain('资源配额')

    await new Promise((resolve) => window.setTimeout(resolve, 240))
    await wrapper.get('form').trigger('submit')
    await new Promise((resolve) => window.setTimeout(resolve, 320))
    expect(document.body.textContent).toContain('保存成功，新的平台设置已生效。')
  })
})

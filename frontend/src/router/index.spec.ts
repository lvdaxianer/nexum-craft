import { createMemoryHistory, createRouter } from 'vue-router'
import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import AppSidebar from '@/components/navigation/AppSidebar.vue'
import router from './index'

describe('scenario template navigation', () => {
  it('resolves the independent session mode routes', () => {
    expect(router.resolve('/sessions').name).toBe('sessions')
    expect(router.resolve('/sessions/archive').name).toBe('session-archive')
  })

  it('resolves the scenario template management route', () => {
    expect(router.resolve('/marketplace/scenario-template').name).toBe('marketplace-scenario-template')
  })

  it('shows the scenario template item under the resource marketplace menu', async () => {
    const testRouter = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/marketplace/scenario-template', component: { template: '<div />' } }],
    })
    await testRouter.push('/marketplace/scenario-template')
    await testRouter.isReady()
    const wrapper = mount(AppSidebar, { props: { open: true }, global: { plugins: [testRouter] } })

    expect(wrapper.text()).toContain('场景模板')
    expect(wrapper.find('a[href="/marketplace/scenario-template"]').exists()).toBe(true)
  })
})

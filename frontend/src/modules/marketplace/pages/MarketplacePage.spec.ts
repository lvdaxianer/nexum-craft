import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it } from 'vitest'
import MarketplacePage from './MarketplacePage.vue'

describe('MarketplacePage', () => {
  it('switches between Skill, MCP, and model resource views', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/marketplace', component: MarketplacePage }],
    })
    await router.push('/marketplace')
    await router.isReady()

    const wrapper = mount(MarketplacePage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    expect(wrapper.get('h1').text()).toBe('资源广场')
    expect(wrapper.text()).toContain('公共 Skill')

    await wrapper.get('[data-market-tab="mcp"]').trigger('click')
    expect(wrapper.text()).toContain('MCP 广场')

    await wrapper.get('[data-market-tab="model"]').trigger('click')
    expect(wrapper.text()).toContain('模型广场')
  })
})

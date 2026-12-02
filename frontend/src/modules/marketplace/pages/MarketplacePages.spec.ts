import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import SkillMarketplacePage from './SkillMarketplacePage.vue'
import McpMarketplacePage from './McpMarketplacePage.vue'
import ModelMarketplacePage from './ModelMarketplacePage.vue'

describe('marketplace pages', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('renders the Skill marketplace view', async () => {
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('SKILL MARKETPLACE')
  })

  it('renders the MCP marketplace view', async () => {
    const wrapper = mount(McpMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('MCP')
  })

  it('renders the model marketplace view', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    await flushPromises()

    expect(wrapper.text()).toContain('模型')
  })
})

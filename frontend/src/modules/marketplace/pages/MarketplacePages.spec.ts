import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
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

  it('opens the model form in a right-side drawer', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')

    expect(wrapper.find('[data-testid="model-form-drawer"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="model-form"]').exists()).toBe(true)
  })

  it('opens the edit form with the selected model', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-edit-button"]').trigger('click')

    expect(wrapper.text()).toContain('编辑模型')
    expect(wrapper.text()).toContain('Nexum Code Pro')
  })

  it('probes a model from its card and renders the measured latency', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-probe-button"]').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('连接正常')
    expect(wrapper.text()).toContain('耗时 128 ms')
  })

  it('requires confirmation before deleting a model', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    const deleteButtons = wrapper.findAll('[data-testid="model-delete-button"]')
    await deleteButtons[1].trigger('click')

    expect(wrapper.text()).toContain('删除模型')
    expect(wrapper.text()).toContain('确认删除“Reasoning Large”？')
  })

  it('keeps the create drawer open when required form fields are missing', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')
    await wrapper.get('[data-testid="model-form"]').trigger('submit')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请完善表单后再提交'))

    expect(wrapper.find('[data-testid="model-form-drawer"]').exists()).toBe(true)
  })
})

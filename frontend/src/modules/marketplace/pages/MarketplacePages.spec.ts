import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import SkillMarketplacePage from './SkillMarketplacePage.vue'
import McpMarketplacePage from './McpMarketplacePage.vue'
import ModelMarketplacePage from './ModelMarketplacePage.vue'
import { useMarketplaceStore } from '../stores/marketplace.store'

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

  it('requires confirmation before revoking MCP authorization', async () => {
    const wrapper = mount(McpMarketplacePage, {
      global: { plugins: [createPinia()] },
    })
    const revokeButton = wrapper.findAll('button').find((button) => button.text() === '撤销授权')

    await revokeButton?.trigger('click')

    expect(wrapper.text()).toContain('撤销 MCP 授权？')
  })

  it('requires confirmation before publishing a Skill publicly', async () => {
    const wrapper = mount(SkillMarketplacePage, {
      global: { plugins: [createPinia()] },
    })
    const publishButton = wrapper.findAll('button').find((button) => button.text() === '设为公共 Skill')

    await publishButton?.trigger('click')

    expect(wrapper.text()).toContain('发布为公共 Skill？')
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
    expect((wrapper.get('input[type="number"]').element as HTMLInputElement).value).toBe('')
    expect(wrapper.find('[data-testid="model-default-button"]').exists()).toBe(false)
    expect(wrapper.find('.el-checkbox').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('设为该类型默认模型')
    expect(wrapper.text()).toContain('探测并保存')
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
    expect(document.body.textContent).toContain('模型探测成功，耗时 128 ms')
  })

  it('requires confirmation before deleting a model', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    const deleteButtons = wrapper.findAll('[data-testid="model-delete-button"]')
    await deleteButtons[1].trigger('click')

    expect(wrapper.text()).toContain('确认删除“Reasoning Large”？')
  })

  it('requires confirmation before disabling an enabled model', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    const toggleButtons = wrapper.findAll('[data-testid="model-toggle-enabled-button"]')
    await toggleButtons[1].trigger('click')

    expect(wrapper.text()).toContain('确认停用模型？')
    expect(wrapper.text()).toContain('停用后，新的 Agent 会话将不能选择此模型')
    expect(wrapper.text()).not.toContain('模型已停用')
  })

  it('keeps requiring confirmation after a model is re-enabled', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })
    const toggleButton = () => wrapper.findAll('[data-testid="model-toggle-enabled-button"]')[1]
    const confirmButton = () => wrapper.get('[data-testid="action-confirm-submit"]')

    await toggleButton().trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="action-confirm-submit"]').exists()).toBe(true))
    await confirmButton().trigger('click')
    await vi.waitFor(() => expect(toggleButton().text()).toContain('启用'))
    await toggleButton().trigger('click')
    await vi.waitFor(() => expect(toggleButton().text()).toContain('停用'))
    await toggleButton().trigger('click')

    expect(wrapper.text()).toContain('确认停用模型？')
  })

  it('keeps the create drawer open when required form fields are missing', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="model-form"]').trigger('submit')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请完善表单后再提交'))

    expect(wrapper.find('[data-testid="model-form-drawer"]').exists()).toBe(true)
  })

  it('does not submit an empty model form before required validation passes', async () => {
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [createPinia()], stubs: { RouterLink: true } },
    })

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="model-form"]').trigger('submit')
    await flushPromises()

    expect(wrapper.text()).toContain('请完善表单后再提交')
    expect(wrapper.text()).not.toContain('模型名称、服务来源和模型标识不能为空')
  })

  it('validates the URL value that is entered in the form', async () => {
    const pinia = createPinia()
    const wrapper = mount(ModelMarketplacePage, {
      global: { plugins: [pinia], stubs: { RouterLink: true } },
    })
    const store = useMarketplaceStore(pinia)

    await wrapper.get('[data-testid="model-create-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('input[placeholder="例如：Nexum Code Pro"]').setValue('Test Model')
    await wrapper.get('input[placeholder="例如：nexum-code-pro"]').setValue('test-model')
    await wrapper.get('input[placeholder="例如：https://gateway.example.com/v1"]').setValue('http://localhost:9000/v1')
    await wrapper.get('input[type="number"]').setValue('65536')
    await wrapper.get('[data-testid="model-form"]').trigger('submit')
    await flushPromises()

    expect(store.modelState.find((model) => model.model === 'test-model')?.accessUrl).toBe('http://localhost:9000/v1')
  })
})

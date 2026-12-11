import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as scenarioTemplateApi from '../scenario-template-api'
import { useScenarioTemplateStore } from '../stores/scenario-template.store'
import ScenarioTemplateFormDrawer from './ScenarioTemplateFormDrawer.vue'

describe('ScenarioTemplateFormDrawer', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplateFormOptionsRequest').mockResolvedValue({
      prompts: [], skills: [],
    })
  })

  it('selects an icon visually and submits it through the real save action', async () => {
    const pinia = createPinia()
    const store = useScenarioTemplateStore(pinia)
    store.state.promptOptions = [{
      id: 'prompt-1', name: '架构 Prompt', description: '', tags: [], content: '你是架构师',
      version: 1, reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1,
    }]
    const wrapper = mount(ScenarioTemplateFormDrawer, {
      props: { open: true, mode: 'create', templateId: null, submitting: false, error: '' },
      global: { plugins: [pinia] },
    })
    await flushPromises()

    expect(wrapper.find('[data-testid="scenario-template-icon-input"]').exists()).toBe(false)
    await wrapper.get('[data-testid="scenario-template-name-input"]').setValue('架构设计场景')
    await wrapper.get('[data-testid="icon-option-架构设计"]').trigger('click')
    expect(wrapper.get('.icon-picker__hint').text()).toContain('已选：架构设计')

    await wrapper.get('[data-testid="scenario-template-prompt-select"]').trigger('click')
    await flushPromises()
    const option = document.querySelector('.el-select-dropdown__item')
    option?.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushPromises()

    await wrapper.get('[data-testid="scenario-template-submit-button"]').trigger('click')
    await flushPromises()

    expect(wrapper.emitted('submit')?.[0]).toEqual([{
      name: '架构设计场景', icon: '🏗️', description: '', promptId: 'prompt-1', skillIds: [],
    }])
  })
})

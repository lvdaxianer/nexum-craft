import { flushPromises, mount } from '@vue/test-utils'
import { nextTick } from 'vue'
import { ElOption } from 'element-plus'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import * as templateApi from '../template-api'
import ProjectCapabilityPicker from './ProjectCapabilityPicker.vue'

const templateOption = {
  id: 'template-1', name: '交付模板', icon: '🚀', description: '标准交付', promptId: 'prompt-1', promptVersion: 1,
  promptSnapshot: '你是一名交付助手。', skills: [], reviewStatus: 'APPROVED' as const,
  publicationStatus: 'PUBLIC' as const, enabled: true, lockVersion: 1, available: true, publishedVersion: 1,
}

function mountPicker() {
  return mount(ProjectCapabilityPicker, {
    props: { templateId: '', templateVersion: null, promptId: '', skillIds: [] },
  })
}

describe('ProjectCapabilityPicker', () => {
  afterEach(() => vi.restoreAllMocks())

  it('shows a semantic loading state while project capability options are loading', async () => {
    let resolveTemplates: ((value: typeof templateOption[]) => void) | undefined
    vi.spyOn(templateApi, 'listScenarioTemplateOptionsRequest').mockReturnValue(new Promise((resolve) => {
      resolveTemplates = resolve
    }))
    vi.spyOn(templateApi, 'listPromptOptionsRequest').mockResolvedValue([])
    vi.spyOn(templateApi, 'listSkillOptionsRequest').mockResolvedValue([])

    const wrapper = mountPicker()
    await nextTick()

    expect(wrapper.get('[data-testid="capability-options-loading"]').attributes('aria-live')).toBe('polite')
    expect(wrapper.find('[data-testid="capability-options-retry"]').exists()).toBe(false)

    resolveTemplates?.([templateOption])
    await flushPromises()
    expect(wrapper.find('[data-testid="capability-options-loading"]').exists()).toBe(false)
  })

  it('hides raw forbidden text and retries without losing the capability picker context', async () => {
    let resolveRetry: ((value: typeof templateOption[]) => void) | undefined
    const listTemplates = vi.spyOn(templateApi, 'listScenarioTemplateOptionsRequest')
      .mockRejectedValueOnce(new ApiError(403, 'FORBIDDEN', '无权限'))
      .mockImplementationOnce(() => new Promise((resolve) => {
        resolveRetry = resolve
      }))
    vi.spyOn(templateApi, 'listPromptOptionsRequest').mockResolvedValue([])
    vi.spyOn(templateApi, 'listSkillOptionsRequest').mockResolvedValue([])

    const wrapper = mountPicker()
    await vi.waitFor(() => expect(wrapper.find('[data-testid="capability-options-error"]').exists()).toBe(true))

    const error = wrapper.get('[data-testid="capability-options-error"]')
    expect(error.text()).toContain('能力选项暂时不可用')
    expect(error.text()).not.toContain('无权限')

    await wrapper.get('[data-testid="capability-options-retry"]').trigger('click')
    expect(wrapper.get('[data-testid="capability-options-retry"]').attributes('disabled')).toBeDefined()
    resolveRetry?.([templateOption])
    await flushPromises()

    expect(listTemplates).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="capability-options-error"]').exists()).toBe(false)
    expect(wrapper.findAllComponents(ElOption)).toHaveLength(1)
  })
})

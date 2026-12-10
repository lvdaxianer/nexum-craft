import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PromptMarketplacePage from './PromptMarketplacePage.vue'
import * as promptApi from '../prompt-api'
import type { PromptResource } from '../prompt.types'

const basePrompt: PromptResource = {
  id: 'prompt-1',
  name: '架构设计',
  description: '架构方案产出',
  tags: ['design'],
  content: '你是一名资深架构师。',
  version: 1,
  reviewStatus: 'APPROVED',
  publicationStatus: 'OFFLINE',
  enabled: false,
  lockVersion: 1,
}

function pageWith(prompt: PromptResource) {
  vi.spyOn(promptApi, 'listPromptResourcesRequest').mockResolvedValue({
    items: [prompt], page: 1, pageSize: 20, total: 1, totalPages: 1,
  })
  return mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
}

describe('Prompt lifecycle actions', () => {
  beforeEach(() => vi.restoreAllMocks())

  it('rejects without requiring or displaying a review comment', async () => {
    const review = vi.spyOn(promptApi, 'reviewPromptResourceRequest').mockResolvedValue({
      ...basePrompt, reviewStatus: 'REJECTED', reviewComment: null,
    })
    const wrapper = pageWith({ ...basePrompt, reviewStatus: 'PENDING' })
    await flushPromises()

    expect(wrapper.text()).not.toContain('#design')
    expect(wrapper.text()).not.toContain('审核意见')
    await wrapper.get('[data-testid="prompt-reject-button"]').trigger('click')
    await wrapper.get('[data-testid="prompt-review-submit-button"]').trigger('click')
    await flushPromises()

    expect(review).toHaveBeenCalledWith('prompt-1', {
      decision: 'REJECT', lockVersion: 1, comment: undefined,
    })
    expect(wrapper.find('[data-testid="prompt-review-dialog"]').exists()).toBe(false)
  })

  it('sends the target enabled state and unlocks publication after success', async () => {
    const enable = vi.spyOn(promptApi, 'setPromptResourceEnabledRequest').mockResolvedValue({
      ...basePrompt, enabled: true, lockVersion: 2,
    })
    const publish = vi.spyOn(promptApi, 'setPromptResourcePublicationRequest').mockResolvedValue({
      ...basePrompt, enabled: true, publicationStatus: 'PUBLIC', lockVersion: 3,
    })
    const wrapper = pageWith(basePrompt)
    await flushPromises()

    const enableButton = wrapper.get('[data-testid="prompt-toggle-enabled-button"]')
    expect(wrapper.get('[data-testid="prompt-toggle-publication-button"]').attributes('disabled')).toBeDefined()
    await enableButton.trigger('click')
    await flushPromises()

    expect(enable).toHaveBeenCalledWith('prompt-1', { published: true, lockVersion: 1 })
    expect(wrapper.text()).toContain('已启用')
    expect(wrapper.get('[data-testid="prompt-toggle-publication-button"]').attributes('disabled')).toBeUndefined()

    await wrapper.get('[data-testid="prompt-toggle-publication-button"]').trigger('click')
    await flushPromises()

    expect(publish).toHaveBeenCalledWith('prompt-1', { published: true, lockVersion: 2 })
    expect(wrapper.text()).toContain('已发布')
  })
})

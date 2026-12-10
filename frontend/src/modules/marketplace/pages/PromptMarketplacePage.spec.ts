import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PromptMarketplacePage from './PromptMarketplacePage.vue'
import * as promptApi from '../prompt-api'
import type { PromptResource } from '../prompt.types'

const prompt: PromptResource = {
  id: 'prompt-1',
  name: '架构设计',
  description: '架构方案产出',
  tags: ['design'],
  content: '你是一名资深架构师。',
  version: 1,
  reviewStatus: 'APPROVED',
  publicationStatus: 'PUBLIC',
  enabled: true,
  lockVersion: 1,
}

describe('Prompt marketplace page', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    vi.spyOn(promptApi, 'listPromptResourcesRequest').mockResolvedValue({
      items: [prompt], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
  })

  it('renders Prompt cards and lifecycle state', async () => {
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.text()).toContain('PROMPT MARKETPLACE')
    expect(wrapper.text()).toContain('架构设计')
    expect(wrapper.text()).toContain('已发布')
  })

  it('opens the editor and creates a Prompt through the API', async () => {
    const create = vi.spyOn(promptApi, 'createPromptResourceRequest').mockResolvedValue(prompt)
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })

    await wrapper.get('[data-testid="prompt-create-button"]').trigger('click')
    expect(wrapper.find('[data-testid="prompt-edit-drawer"]').exists()).toBe(true)
    await wrapper.get('[data-testid="prompt-name-input"] input').setValue('新的 Prompt')
    await wrapper.get('[data-testid="prompt-content-input"] textarea').setValue('新的提示词正文')
    await wrapper.get('[data-testid="prompt-submit-button"]').trigger('click')
    await flushPromises()

    expect(create).toHaveBeenCalledWith(expect.objectContaining({ name: '新的 Prompt', content: '新的提示词正文' }))
  })
})

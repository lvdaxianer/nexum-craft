import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessageBox } from 'element-plus'
import PromptMarketplacePage from './PromptMarketplacePage.vue'
import * as promptApi from '../prompt-api'
import type { PromptResource } from '../prompt.types'

function buildPrompt(overrides: Partial<PromptResource> = {}): PromptResource {
  return {
    id: 'prompt-delete-1',
    name: '可删除 Prompt',
    description: '删除测试',
    tags: [],
    content: '请输出测试内容',
    version: 1,
    reviewStatus: 'APPROVED',
    publicationStatus: 'OFFLINE',
    enabled: false,
    lockVersion: 3,
    ...overrides,
  }
}

describe('Prompt delete actions', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('requires Element Plus confirmation and removes the prompt after successful deletion', async () => {
    const prompt = buildPrompt()
    vi.spyOn(promptApi, 'listPromptResourcesRequest').mockResolvedValue({ items: [prompt], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const remove = vi.spyOn(promptApi, 'deletePromptResourceRequest').mockResolvedValue(null)
    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="prompt-delete-button"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalledWith(
      '删除“可删除 Prompt”？删除后将从 Prompt 资源中移除。',
      '确认删除 Prompt？',
      expect.objectContaining({ type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }),
    )
    expect(remove).toHaveBeenCalledWith('prompt-delete-1', 3)
    expect(wrapper.find('[data-testid="prompt-card-prompt-delete-1"]').exists()).toBe(false)
  })

  it('keeps the prompt visible when deletion fails', async () => {
    const prompt = buildPrompt()
    vi.spyOn(promptApi, 'listPromptResourcesRequest').mockResolvedValue({ items: [prompt], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    vi.spyOn(promptApi, 'deletePromptResourceRequest').mockRejectedValue(new Error('Prompt 状态不允许当前操作'))
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="prompt-delete-button"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="prompt-card-prompt-delete-1"]').exists()).toBe(true)
  })
})

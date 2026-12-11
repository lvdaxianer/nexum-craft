import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import PromptMarketplacePage from './PromptMarketplacePage.vue'
import PromptEditDrawer from '../components/PromptEditDrawer.vue'
import * as promptApi from '../prompt-api'
import type { PageResult } from '@/api/pagination'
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

const promptVersions = [
  { id: 'version-2', promptId: 'prompt-1', version: 2, createdAt: '2026-12-11T10:00:00Z', current: true },
  { id: 'version-1', promptId: 'prompt-1', version: 1, createdAt: '2026-12-10T10:00:00Z', current: false },
]

describe('Prompt marketplace page', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    vi.spyOn(promptApi, 'listPromptResourcesRequest').mockResolvedValue({
      items: [prompt], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
    vi.spyOn(promptApi, 'listPromptVersionsRequest').mockResolvedValue({ items: promptVersions, page: 1, pageSize: 20, total: 2, totalPages: 1 })
    vi.spyOn(promptApi, 'getPromptVersionRequest').mockResolvedValue({ ...promptVersions[1], content: '旧版本正文' })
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
    await wrapper.get('textarea[data-testid="prompt-content-input"]').setValue('新的提示词正文')
    await wrapper.get('[data-testid="prompt-submit-button"]').trigger('click')
    await flushPromises()

    expect(create).toHaveBeenCalledWith(expect.objectContaining({
      name: '新的 Prompt', description: '', tags: [], content: '新的提示词正文',
    }))
  })

  it('clamps long card titles to one line and previews to four lines', async () => {
    const longPrompt: PromptResource = {
      ...prompt,
      name: '测试提示词测试提示词测试提示词测试提示词测试提示词测试提示词',
      content: '赛飞速度分段锁定时速度方式分时段分时\n'.repeat(20),
    }
    vi.mocked(promptApi.listPromptResourcesRequest).mockResolvedValueOnce({
      items: [longPrompt], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    const card = wrapper.get('[data-testid="prompt-card-prompt-1"]')
    const title = card.get('.resource-card__title')
    const preview = card.get('[data-testid="prompt-card-preview"]')
    expect(title.attributes('title')).toBe(longPrompt.name)
    expect(preview.attributes('title')).toBe(longPrompt.content)
  })

  it('marks the publish button as disabled when the prompt is not enabled', async () => {
    const offlineApproved: PromptResource = {
      ...prompt, enabled: false, publicationStatus: 'OFFLINE',
    }
    vi.mocked(promptApi.listPromptResourcesRequest).mockResolvedValueOnce({
      items: [offlineApproved], page: 1, pageSize: 20, total: 1, totalPages: 1,
    })
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    const publishButton = wrapper.get('[data-testid="prompt-toggle-publication-button"]')
    expect(publishButton.attributes('disabled')).toBeDefined()
    expect(publishButton.classes()).toContain('is-disabled')
  })

  it('clears validation state when switching from edit back to a new create drawer', async () => {
    const wrapper = mount(PromptEditDrawer, {
      props: { open: true, mode: 'edit', promptId: 'prompt-1', submitting: false, error: '' },
      global: { plugins: [createPinia()] },
    })
    await flushPromises()
    await wrapper.get('[data-testid="prompt-name-input"] input').setValue('')
    await wrapper.get('textarea[data-testid="prompt-content-input"]').setValue('')
    await wrapper.get('[data-testid="prompt-submit-button"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('.el-form-item.is-error').exists()).toBe(true)

    await wrapper.setProps({ open: false, mode: 'create', promptId: null })
    await flushPromises()
    await wrapper.setProps({ open: true })
    await flushPromises()

    expect(wrapper.find('.el-form-item.is-error').exists()).toBe(false)
    expect(wrapper.find('.el-form-item__error').exists()).toBe(false)
    expect((wrapper.get('[data-testid="prompt-name-input"] input').element as HTMLInputElement).value).toBe('')
  })

  it('shows skeleton on initial load and keeps cards mounted with refresh feedback', async () => {
    let resolveInitial!: (value: PageResult<PromptResource>) => void
    vi.mocked(promptApi.listPromptResourcesRequest).mockImplementationOnce(
      () => new Promise((resolve) => { resolveInitial = resolve }),
    )
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.find('[role="status"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('刷新中…')

    resolveInitial({ items: [prompt], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    await flushPromises()
    expect(wrapper.find('[data-testid="prompt-card-prompt-1"]').exists()).toBe(true)
    const gridBefore = wrapper.get('.resource-grid').element

    let resolveRefresh!: (value: PageResult<PromptResource>) => void
    vi.mocked(promptApi.listPromptResourcesRequest).mockImplementationOnce(
      () => new Promise((resolve) => { resolveRefresh = resolve }),
    )
    await wrapper.get('[data-testid="prompt-refresh-button"]').trigger('click')
    await flushPromises()

    expect(wrapper.get('.resource-grid').element).toBe(gridBefore)
    expect(wrapper.get('[data-testid="prompt-refresh-button"]').text()).toContain('刷新中…')
    expect(wrapper.find('[data-testid="prompt-list-refreshing"]').exists()).toBe(true)

    resolveRefresh({ items: [prompt], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    await flushPromises()
    expect(wrapper.find('[data-testid="prompt-list-refreshing"]').exists()).toBe(false)
  })

  it('keeps typed name reactive and omits description and tag fields', async () => {
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await wrapper.get('[data-testid="prompt-create-button"]').trigger('click')
    await flushPromises()

    const drawer = wrapper.get('[data-testid="prompt-edit-drawer"]')
    expect(drawer.text()).not.toContain('描述')
    expect(drawer.text()).not.toContain('标签')

    const nameInput = wrapper.get('[data-testid="prompt-name-input"] input')
    await nameInput.setValue('架构设计助手')
    await nameInput.trigger('blur')
    await flushPromises()
    expect((nameInput.element as HTMLInputElement).value).toBe('架构设计助手')
  })

  it('blocks empty submission with Element Plus inline form validation', async () => {
    vi.useFakeTimers()
    try {
      const create = vi.spyOn(promptApi, 'createPromptResourceRequest').mockResolvedValue(prompt)
      const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
      await wrapper.get('[data-testid="prompt-create-button"]').trigger('click')
      await vi.advanceTimersByTimeAsync(0)
      await flushPromises()

      await wrapper.get('[data-testid="prompt-submit-button"]').trigger('click')
      await flushPromises()
      await vi.advanceTimersByTimeAsync(150)
      await flushPromises()

      const drawer = wrapper.get('[data-testid="prompt-edit-drawer"]')
      expect(create).not.toHaveBeenCalled()
      expect(drawer.text()).toContain('请输入 Prompt 名称')
      expect(drawer.text()).toContain('请输入提示词正文')
      expect(drawer.find('.el-form-item.is-error').exists()).toBe(true)
    } finally {
      vi.useRealTimers()
    }
  })

  it('opens a multi-version list and switches to detail inside the same drawer', async () => {
    const getVersion = vi.mocked(promptApi.getPromptVersionRequest)
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="prompt-version-history-button"]').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('v2')
    expect(wrapper.text()).toContain('v1')
    expect(wrapper.find('[data-testid="prompt-version-history-drawer"]').exists()).toBe(true)

    await wrapper.get('[data-testid="prompt-version-row-v1"]').trigger('click')
    await flushPromises()

    expect(getVersion).toHaveBeenCalledWith('prompt-1', 1)
    expect(wrapper.get('[data-testid="prompt-version-detail"]').text()).toContain('旧版本正文')
    expect(wrapper.find('[data-testid="prompt-version-row-v1"]').exists()).toBe(false)

    await wrapper.get('[data-testid="prompt-version-back"]').trigger('click')
    expect(wrapper.find('[data-testid="prompt-version-row-v2"]').exists()).toBe(true)
  })

  it('prevents repeated version detail requests while the first click is pending', async () => {
    let resolveDetail!: (value: typeof promptVersions[1] & { content: string }) => void
    const getVersion = vi.mocked(promptApi.getPromptVersionRequest)
    getVersion.mockImplementationOnce(() => new Promise((resolve) => { resolveDetail = resolve }))
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="prompt-version-history-button"]').trigger('click')
    await flushPromises()
    const row = wrapper.get('[data-testid="prompt-version-row-v1"]')
    await row.trigger('click')
    await row.trigger('click')

    expect(getVersion).toHaveBeenCalledTimes(1)
    resolveDetail({ ...promptVersions[1], content: '旧版本正文' })
    await flushPromises()
    expect(wrapper.get('[data-testid="prompt-version-detail"]').text()).toContain('旧版本正文')
  })

  it('keeps the selected version context and offers retry after a detail failure', async () => {
    const getVersion = vi.mocked(promptApi.getPromptVersionRequest)
    getVersion.mockRejectedValueOnce(new Error('版本详情加载失败')).mockResolvedValueOnce({ ...promptVersions[0], content: '当前版本正文' })
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="prompt-version-history-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="prompt-version-row-v2"]').trigger('click')
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toContain('版本详情加载失败')
    await wrapper.get('[role="alert"] .el-button').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="prompt-version-detail"]').text()).toContain('当前版本正文')
  })

  it('renders version detail as safe markdown and offers pagination for older versions', async () => {
    vi.mocked(promptApi.listPromptVersionsRequest).mockResolvedValueOnce({
      items: [promptVersions[0]], page: 1, pageSize: 20, total: 25, totalPages: 2,
    })
    vi.mocked(promptApi.getPromptVersionRequest).mockResolvedValueOnce({
      ...promptVersions[1], content: '## 架构原则\n- **高可用**\n<script>alert(1)</script>',
    })
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="prompt-version-history-button"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="prompt-version-pagination"]').exists()).toBe(true)

    await wrapper.get('[data-testid="prompt-version-row-v2"]').trigger('click')
    await flushPromises()

    const detail = wrapper.get('[data-testid="prompt-version-detail"]')
    expect(detail.get('.markdown-body h2').text()).toBe('架构原则')
    expect(detail.find('strong').text()).toBe('高可用')
    expect(detail.html()).not.toContain('<script>')
    expect(detail.text()).toContain('复制 Markdown 原文')
  })

  it('shows the reusable empty state when a Prompt has no version history', async () => {
    vi.mocked(promptApi.listPromptVersionsRequest).mockResolvedValueOnce({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 1 })
    const wrapper = mount(PromptMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="prompt-version-history-button"]').trigger('click')
    await flushPromises()

    expect(wrapper.text()).toContain('暂无版本记录')
    expect(wrapper.text()).toContain('发布或保存 Prompt 后，可以在这里查看历史快照。')
  })
})

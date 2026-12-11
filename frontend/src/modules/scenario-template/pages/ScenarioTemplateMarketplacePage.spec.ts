import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { ElMessageBox } from 'element-plus'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as scenarioTemplateApi from '../scenario-template-api'
import ScenarioTemplateFormDrawer from '../components/ScenarioTemplateFormDrawer.vue'
import ScenarioTemplateMarketplacePage from './ScenarioTemplateMarketplacePage.vue'
import type { ScenarioTemplateResource } from '../scenario-template.types'

const template: ScenarioTemplateResource = {
  id: 'template-1', name: '问答模板', icon: '✦', description: '用于问答项目', promptId: 'prompt-1',
  promptVersion: 2, promptSnapshot: '回答用户问题', skills: [], reviewStatus: 'APPROVED',
  publicationStatus: 'OFFLINE', enabled: false, lockVersion: 1, available: false,
  unavailableReason: null, publishedVersion: 0,
}

describe('scenario template marketplace page', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplatesRequest').mockResolvedValue({ items: [template], page: 1, pageSize: 20, total: 1, totalPages: 1 })
  })

  it('renders the management entry and keeps the list mounted during refresh', async () => {
    const wrapper = mount(ScenarioTemplateMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.text()).toContain('场景模板资源')
    expect(wrapper.text()).toContain('问答模板')
    const list = wrapper.get('[data-testid="scenario-template-list"]').element
    let resolveRefresh!: (value: ScenarioTemplateResource[]) => void
    vi.mocked(scenarioTemplateApi.listScenarioTemplatesRequest).mockImplementationOnce(
      () => new Promise((resolve) => { resolveRefresh = (items) => resolve({ items, page: 1, pageSize: 20, total: 1, totalPages: 1 }) }),
    )
    await wrapper.get('[data-testid="scenario-template-refresh-button"]').trigger('click')
    expect(wrapper.get('[data-testid="scenario-template-list"]').element).toBe(list)
    expect(wrapper.text()).toContain('刷新中')
    resolveRefresh([template])
    await flushPromises()
  })

  it('shows a recoverable list error and retries without losing the page context', async () => {
    const list = vi.mocked(scenarioTemplateApi.listScenarioTemplatesRequest)
    list.mockRejectedValueOnce(new Error('列表加载失败')).mockResolvedValueOnce({ items: [template], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const wrapper = mount(ScenarioTemplateMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toContain('列表加载失败')
    await wrapper.get('[role="alert"] .el-button').trigger('click')
    await flushPromises()
    expect(wrapper.text()).toContain('问答模板')
  })

  it('opens the edit form and preserves context when a save fails', async () => {
    const update = vi.spyOn(scenarioTemplateApi, 'updateScenarioTemplateRequest').mockRejectedValue(new Error('保存失败'))
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplateFormOptionsRequest').mockResolvedValue({
      prompts: [{ id: 'prompt-1', name: '问答 Prompt', description: '', tags: [], content: '回答', version: 2, reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1 }],
      skills: [],
    })
    const wrapper = mount(ScenarioTemplateMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()
    await wrapper.get('[data-testid="scenario-template-edit-button"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="scenario-template-name-input"]').setValue('编辑后的模板')
    await wrapper.findComponent(ScenarioTemplateFormDrawer).vm.$emit('submit', {
      name: '编辑后的模板', icon: '✦', description: '用于问答项目', promptId: 'prompt-1', skillIds: [],
    })
    await flushPromises()

    expect(update).toHaveBeenCalled()
    expect(wrapper.find('[data-testid="scenario-template-form-drawer"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('保存失败')
  })

  it('requires explicit confirmation before deleting a template', async () => {
    const confirm = vi.spyOn(ElMessageBox, 'confirm') as unknown as { mockImplementation: (implementation: () => Promise<string>) => unknown; mockRestore: () => void }
    confirm.mockImplementation(async () => 'confirm')
    const remove = vi.spyOn(scenarioTemplateApi, 'deleteScenarioTemplateRequest').mockResolvedValue(null)
    const wrapper = mount(ScenarioTemplateMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="scenario-template-delete-button"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalled()
    expect(remove).toHaveBeenCalledWith('template-1', 1)
    confirm.mockRestore()
  })

  it('requires explicit confirmation before publishing a template', async () => {
    const enabledTemplate = { ...template, enabled: true }
    vi.mocked(scenarioTemplateApi.listScenarioTemplatesRequest).mockResolvedValueOnce({ items: [enabledTemplate], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const publish = vi.spyOn(scenarioTemplateApi, 'setScenarioTemplatePublicationRequest').mockResolvedValue({ ...enabledTemplate, publicationStatus: 'PUBLIC', publishedVersion: 1, lockVersion: 2 })
    const confirm = vi.spyOn(ElMessageBox, 'confirm') as unknown as { mockImplementation: (implementation: () => Promise<string>) => unknown; mockRestore: () => void }
    confirm.mockImplementation(async () => 'confirm')
    const wrapper = mount(ScenarioTemplateMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="scenario-template-toggle-publication-button"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalled()
    expect(publish).toHaveBeenCalledWith('template-1', { published: true, lockVersion: 1 })
    confirm.mockRestore()
  })

  it('opens the version history drawer from a published template card', async () => {
    const publishedTemplate = { ...template, enabled: true, publicationStatus: 'PUBLIC' as const, publishedVersion: 1 }
    vi.mocked(scenarioTemplateApi.listScenarioTemplatesRequest).mockResolvedValueOnce({ items: [publishedTemplate], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplateVersionsRequest').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    const wrapper = mount(ScenarioTemplateMarketplacePage, { global: { plugins: [createPinia()] } })
    await flushPromises()

    await wrapper.get('[data-testid="scenario-template-version-history-button"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="scenario-template-version-history-drawer"]').exists()).toBe(true)
    expect(wrapper.text()).toContain('暂无版本记录')
  })
})

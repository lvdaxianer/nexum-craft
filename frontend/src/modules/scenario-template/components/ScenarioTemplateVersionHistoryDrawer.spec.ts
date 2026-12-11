import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as scenarioTemplateApi from '../scenario-template-api'
import { useScenarioTemplateStore } from '../stores/scenario-template.store'
import ScenarioTemplateVersionHistoryDrawer from './ScenarioTemplateVersionHistoryDrawer.vue'
import type { ScenarioTemplateResource } from '../scenario-template.types'

const template: ScenarioTemplateResource = {
  id: 'template-1', name: '交付模板', icon: '✦', description: '固定组合', promptId: 'prompt-1', promptVersion: 3,
  promptSnapshot: '当前 Prompt', skills: [], reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true,
  lockVersion: 3, available: true, unavailableReason: null, publishedVersion: 2,
}
const versions = [
  { version: 2, name: '交付模板', promptVersion: 3, skillCount: 1, contentHash: 'sha-v2', publishedBy: 'admin', publishedAt: '2026-12-11T10:00:00Z', current: true },
  { version: 1, name: '交付模板', promptVersion: 2, skillCount: 0, contentHash: 'sha-v1', publishedBy: 'admin', publishedAt: '2026-12-10T10:00:00Z', current: false },
]

describe('scenario template version history drawer', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplateVersionsRequest').mockResolvedValue({ items: versions, page: 1, pageSize: 20, total: 2, totalPages: 1 })
    vi.spyOn(scenarioTemplateApi, 'getScenarioTemplateVersionRequest').mockResolvedValue({
      ...versions[1], icon: '✦', description: '固定组合', promptId: 'prompt-1', promptVersionId: 'prompt-version-2', promptContent: '固定 Prompt 正文',
      skills: [{ skillId: 'skill-1', skillVersion: 1, skillName: 'Git 助手', objectKey: 'skills/git.zip', sortOrder: 0 }],
    })
  })

  it('shows current version, opens a selected detail, returns to the list, and closes', async () => {
    const pinia = createPinia()
    const store = useScenarioTemplateStore(pinia)
    store.state.items = [template]
    const close = vi.fn()
    const wrapper = mount(ScenarioTemplateVersionHistoryDrawer, { props: { open: true, templateId: 'template-1', onClose: close }, global: { plugins: [pinia] } })
    await flushPromises()

    expect(wrapper.text()).toContain('当前')
    await wrapper.get('[data-testid="scenario-template-version-row-v1"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="scenario-template-version-detail"]').text()).toContain('固定 Prompt 正文')
    await wrapper.get('[data-testid="scenario-template-version-back"]').trigger('click')
    expect(wrapper.find('[data-testid="scenario-template-version-row-v2"]').exists()).toBe(true)
    await wrapper.get('[aria-label="关闭版本历史"]').trigger('click')
    expect(close).toHaveBeenCalled()
  })

  it('keeps the drawer open and retries a failed version list', async () => {
    const list = vi.mocked(scenarioTemplateApi.listScenarioTemplateVersionsRequest)
    list.mockRejectedValueOnce(new Error('版本列表加载失败')).mockResolvedValueOnce({ items: versions, page: 1, pageSize: 20, total: 2, totalPages: 1 })
    const pinia = createPinia()
    const store = useScenarioTemplateStore(pinia)
    store.state.items = [template]
    const wrapper = mount(ScenarioTemplateVersionHistoryDrawer, { props: { open: true, templateId: 'template-1' }, global: { plugins: [pinia] } })
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toContain('版本列表加载失败')
    await wrapper.get('[role="alert"] .el-button').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="scenario-template-version-row-v2"]').exists()).toBe(true)
  })

  it('keeps the selected version and retries a failed detail request', async () => {
    const detail = vi.mocked(scenarioTemplateApi.getScenarioTemplateVersionRequest)
    detail.mockRejectedValueOnce(new Error('版本详情加载失败')).mockResolvedValueOnce({
      ...versions[1], icon: '✦', description: '固定组合', promptId: 'prompt-1', promptVersionId: 'prompt-version-2', promptContent: '固定 Prompt 正文',
      skills: [{ skillId: 'skill-1', skillVersion: 1, skillName: 'Git 助手', objectKey: 'skills/git.zip', sortOrder: 0 }],
    })
    const pinia = createPinia()
    const store = useScenarioTemplateStore(pinia)
    store.state.items = [template]
    const wrapper = mount(ScenarioTemplateVersionHistoryDrawer, { props: { open: true, templateId: 'template-1' }, global: { plugins: [pinia] } })
    await flushPromises()

    await wrapper.get('[data-testid="scenario-template-version-row-v1"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[role="alert"]').text()).toContain('版本详情加载失败')
    await wrapper.get('[role="alert"] .el-button').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="scenario-template-version-detail"]').text()).toContain('固定 Prompt 正文')
  })
})

import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as scenarioTemplateApi from '../scenario-template-api'
import { useScenarioTemplateStore } from './scenario-template.store'

const versions = [
  { version: 2, name: '交付模板', promptVersion: 3, skillCount: 1, contentHash: 'sha-v2', publishedBy: 'admin', publishedAt: '2026-12-11T10:00:00Z', current: true },
  { version: 1, name: '交付模板', promptVersion: 2, skillCount: 0, contentHash: 'sha-v1', publishedBy: 'admin', publishedAt: '2026-12-10T10:00:00Z', current: false },
]

describe('scenario template version history store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('loads the version list and a selected read-only detail', async () => {
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplateVersionsRequest').mockResolvedValue({ items: versions, page: 1, pageSize: 20, total: 2, totalPages: 1 })
    vi.spyOn(scenarioTemplateApi, 'getScenarioTemplateVersionRequest').mockResolvedValue({
      ...versions[1], icon: '✦', description: '固定组合', promptId: 'prompt-1', promptVersionId: 'prompt-version-2', promptContent: '固定 Prompt 正文',
      skills: [{ skillId: 'skill-1', skillVersion: 1, skillName: 'Git 助手', objectKey: 'skills/git.zip', sortOrder: 0 }],
    })

    const store = useScenarioTemplateStore()
    await store.loadTemplateVersions('template-1')
    expect(store.versionStates['template-1'].items).toEqual(versions)
    expect(store.versionStates['template-1'].items.find((item) => item.current)?.version).toBe(2)

    await store.loadTemplateVersion('template-1', 1)
    expect(store.versionStates['template-1'].detail).toMatchObject({ version: 1, promptContent: '固定 Prompt 正文' })
    expect(store.versionStates['template-1'].detailLoading).toBe(false)
  })

  it('keeps a version-list failure recoverable for the opened template', async () => {
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplateVersionsRequest').mockRejectedValue(new Error('版本列表加载失败'))

    const store = useScenarioTemplateStore()
    await store.loadTemplateVersions('template-1')

    expect(store.versionStates['template-1'].error).toBe('版本列表加载失败')
    expect(store.versionStates['template-1']).toBeDefined()
  })
})

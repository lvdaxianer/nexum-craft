import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as scenarioTemplateApi from '../scenario-template-api'
import { useScenarioTemplateStore } from './scenario-template.store'
import type { ScenarioTemplateResource } from '../scenario-template.types'

const template: ScenarioTemplateResource = {
  id: 'template-1', name: '问答模板', icon: '✦', description: '用于问答项目', promptId: 'prompt-1',
  promptVersion: 2, promptSnapshot: '回答用户问题', skills: [], reviewStatus: 'APPROVED',
  publicationStatus: 'OFFLINE', enabled: false, lockVersion: 1, available: false,
  unavailableReason: null, publishedVersion: 0,
}

describe('scenario template store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('loads templates and incrementally merges a successful lifecycle response', async () => {
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplatesRequest').mockResolvedValue({ items: [template], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    const enabled = vi.spyOn(scenarioTemplateApi, 'setScenarioTemplateEnabledRequest').mockResolvedValue({ ...template, enabled: true, lockVersion: 2 })
    const store = useScenarioTemplateStore()

    await store.loadTemplates()
    const original = store.state.items[0]
    await store.setEnabled('template-1', true)

    expect(enabled).toHaveBeenCalledWith('template-1', { published: true, lockVersion: 1 })
    expect(store.findTemplate('template-1')).toMatchObject({ enabled: true, lockVersion: 2 })
    expect(store.state.items).toHaveLength(1)
    expect(store.state.items[0]).not.toBe(original)
  })

  it('keeps an action pending until the request settles and recovers after failure', async () => {
    vi.spyOn(scenarioTemplateApi, 'listScenarioTemplatesRequest').mockResolvedValue({ items: [template], page: 1, pageSize: 20, total: 1, totalPages: 1 })
    let rejectRequest!: (reason: Error) => void
    const publication = vi.spyOn(scenarioTemplateApi, 'setScenarioTemplatePublicationRequest').mockImplementationOnce(
      () => new Promise((_, reject) => { rejectRequest = reject }),
    )
    const store = useScenarioTemplateStore()
    await store.loadTemplates()

    const request = store.setPublication('template-1', true)
    expect(store.pendingActions['template-1']).toBe(true)
    rejectRequest(new Error('发布失败'))
    await expect(request).rejects.toThrow('发布失败')
    expect(store.pendingActions['template-1']).toBeUndefined()
    expect(publication).toHaveBeenCalledTimes(1)
  })

  it('refreshes prompt options when a previous load only returned skills', async () => {
    const loadOptions = vi.spyOn(scenarioTemplateApi, 'listScenarioTemplateFormOptionsRequest')
      .mockResolvedValueOnce({
        prompts: [],
        skills: [{ id: 'skill-1', name: 'Git 助手', description: '', tags: [], version: 1, fileSize: 1, originalFilename: 'git.zip', reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1 }],
      })
      .mockResolvedValueOnce({
        prompts: [{ id: 'prompt-1', name: '已发布 Prompt', description: '', tags: [], content: '回答问题', version: 1, reviewStatus: 'APPROVED', publicationStatus: 'PUBLIC', enabled: true, lockVersion: 1 }],
        skills: [],
      })
    const store = useScenarioTemplateStore()

    await store.loadFormOptions()
    await store.loadFormOptions()

    expect(loadOptions).toHaveBeenCalledTimes(2)
    expect(store.state.promptOptions).toHaveLength(1)
    expect(store.state.promptOptions[0].name).toBe('已发布 Prompt')
  })
})

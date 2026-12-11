import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import {
  createScenarioTemplateRequest,
  deleteScenarioTemplateRequest,
  listScenarioTemplatesRequest,
  reviewScenarioTemplateRequest,
  setScenarioTemplateEnabledRequest,
  setScenarioTemplatePublicationRequest,
  updateScenarioTemplateRequest,
} from './scenario-template-api'
import type { ScenarioTemplateFormInput, ScenarioTemplateResource } from './scenario-template.types'

const template: ScenarioTemplateResource = {
  id: 'template-1', name: '问答模板', icon: '✦', description: '用于问答项目', promptId: 'prompt-1',
  promptVersion: 2, promptSnapshot: '回答用户问题', skills: [], reviewStatus: 'PENDING',
  publicationStatus: 'OFFLINE', enabled: false, lockVersion: 1, available: false,
  unavailableReason: null, publishedVersion: 0,
}

const input: ScenarioTemplateFormInput = {
  name: '问答模板', icon: '✦', description: '用于问答项目', promptId: 'prompt-1', skillIds: [],
}

describe('scenario template API', () => {
  beforeEach(() => vi.restoreAllMocks())

  it('normalizes UUID fields and sends the management routes', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({ items: [template], page: 2, pageSize: 10, total: 11, totalPages: 2 })
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue({ ...template, id: 1 })
    const put = vi.spyOn(apiClient, 'put').mockResolvedValue({ ...template, id: 1 })
    const del = vi.spyOn(apiClient, 'delete').mockResolvedValue(null)

    const listed = await listScenarioTemplatesRequest({ page: 2, pageSize: 10 })
    await createScenarioTemplateRequest(input)
    await updateScenarioTemplateRequest('template-1', { ...input, name: '新模板', lockVersion: 1 })
    await reviewScenarioTemplateRequest('template-1', { decision: 'APPROVE', lockVersion: 1 })
    await setScenarioTemplateEnabledRequest('template-1', { published: true, lockVersion: 1 })
    await setScenarioTemplatePublicationRequest('template-1', { published: true, lockVersion: 2 })
    await deleteScenarioTemplateRequest('template-1', 3)

    expect(listed.items[0].id).toBe('template-1')
    expect(listed.page).toBe(2)
    expect(get).toHaveBeenCalledWith('/scenario-templates', { query: { page: 2, pageSize: 10 } })
    expect(post).toHaveBeenNthCalledWith(1, '/scenario-templates', input)
    expect(post).toHaveBeenNthCalledWith(2, '/scenario-templates/template-1/review', { decision: 'APPROVE', lockVersion: 1 })
    expect(post).toHaveBeenNthCalledWith(3, '/scenario-templates/template-1/enabled', { published: true, lockVersion: 1 })
    expect(post).toHaveBeenNthCalledWith(4, '/scenario-templates/template-1/publication', { published: true, lockVersion: 2 })
    expect(put).toHaveBeenCalledWith('/scenario-templates/template-1', { ...input, name: '新模板', lockVersion: 1 })
    expect(del).toHaveBeenCalledWith('/scenario-templates/template-1', { query: { lockVersion: 3 } })
  })

  it('normalizes a legacy array response into a paginated list', async () => {
    vi.spyOn(apiClient, 'get').mockResolvedValue([template] as never)

    const listed = await listScenarioTemplatesRequest()

    expect(listed).toEqual({ items: [template], page: 1, pageSize: 20, total: 1, totalPages: 1 })
  })
})

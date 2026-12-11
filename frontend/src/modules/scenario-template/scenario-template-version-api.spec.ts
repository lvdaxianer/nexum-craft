import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import {
  getScenarioTemplateVersionRequest,
  listScenarioTemplateVersionsRequest,
} from './scenario-template-api'

describe('scenario template version API', () => {
  beforeEach(() => vi.restoreAllMocks())

  it('normalizes version summaries and uses the paginated list route', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({
      items: [{ version: 2, name: '交付模板', promptVersion: 3, skillCount: 1, contentHash: 'sha-v2', publishedBy: 'admin', publishedAt: '2026-12-11T10:00:00Z', current: true }],
      page: 2,
      pageSize: 5,
      total: 6,
      totalPages: 2,
    })

    const result = await listScenarioTemplateVersionsRequest('template/1', { page: 2, pageSize: 5 })

    expect(result.items[0]).toMatchObject({ version: 2, promptVersion: 3, current: true })
    expect(get).toHaveBeenCalledWith('/scenario-templates/template%2F1/versions', { query: { page: 2, pageSize: 5 } })
  })

  it('normalizes fixed Prompt and Skill snapshots in a read-only detail', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({
      version: 1,
      name: '交付模板',
      icon: '✦',
      description: '固定组合',
      promptId: 101,
      promptVersionId: 202,
      promptContent: '固定 Prompt 正文',
      skills: [{ skillId: 303, skillVersion: 4, skillName: 'Git 助手', objectKey: 'skills/git.zip', sortOrder: 0 }],
      contentHash: 'sha-v1',
      publishedBy: 'admin',
      publishedAt: '2026-12-10T10:00:00Z',
      current: false,
    })

    const result = await getScenarioTemplateVersionRequest('template/1', 1)

    expect(result).toMatchObject({ version: 1, promptId: '101', promptVersionId: '202', current: false })
    expect(result.skills[0]).toMatchObject({ skillId: '303', skillVersion: 4 })
    expect(get).toHaveBeenCalledWith('/scenario-templates/template%2F1/versions/1')
  })
})

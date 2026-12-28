import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { listWorkspacesRequest } from './api'

describe('workspace list API contract', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
  })

  it('requests a paged card response and does not materialize detail fields', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({
      items: [{
        id: 'workspace-main',
        name: '主线开发',
        projectId: 'project-nexum',
        projectName: 'Nexum Craft 平台',
        type: 'git',
        branch: 'develop',
        status: 'ready',
        tags: ['开发'],
        updatedAt: '刚刚',
        archived: false,
      }],
      page: 2,
      pageSize: 20,
      total: 21,
      totalPages: 2,
    } as never)

    const result = await listWorkspacesRequest('project-nexum', 2, 20)

    expect(get).toHaveBeenCalledWith('/workspaces', {
      query: { projectId: 'project-nexum', page: 2, pageSize: 20 },
    })
    expect(result).toMatchObject({
      page: 2,
      pageSize: 20,
      total: 21,
      items: [{ id: 'workspace-main', name: '主线开发', path: '' }],
    })
    expect(result.items[0].agentTask).toBeUndefined()
  })
})

import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { getProjectRequest, getProjectSummaryRequest, listProjectsRequest, updateProjectRepositoriesRequest } from './api'
import { listWorkspacesRequest } from '@/modules/workspace/api'

describe('scoped overlay API requests', () => {
  const requestSpy = vi.spyOn(mockApiTransport, 'request')

  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    requestSpy.mockClear()
  })

  it('loads one project by id', async () => {
    const project = await getProjectRequest('project-nexum')

    expect(project.id).toBe('project-nexum')
    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({ method: 'GET', path: '/projects/project-nexum' }))
  })

  it('sends the server-side project page query', async () => {
    const page = await listProjectsRequest({ page: 2, pageSize: 10, like: '压测', archived: false })

    expect(page.page).toBe(2)
    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'GET',
      path: '/projects',
      query: { page: 2, size: 10, like: '压测', archived: false },
    }))
  })

  it('normalizes project cards without detail-only model payloads', async () => {
    const page = await listProjectsRequest()

    expect(page.items[0]).toMatchObject({ workspaceCount: 3, memberCount: 12 })
    expect(page.items[0].textModelId).toBe('')
    expect(page.items[0].textModel).toBeUndefined()
  })

  it('loads project tab counts through the independent summary endpoint', async () => {
    const summary = await getProjectSummaryRequest()

    expect(summary).toEqual({ activeCount: 3, archivedCount: 0 })
    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'GET',
      path: '/projects/summary',
    }))
  })

  it('sends the complete repository list through the project update contract', async () => {
    await updateProjectRepositoriesRequest('project-nexum', {
      name: 'Nexum Craft 平台',
      description: '企业私有化 AI Coding 平台原型',
      scenario: 'delivery',
      type: 'git',
      source: 'https://git.example.com/team/web.git',
      textModelId: 'model-nexum',
      multimodalModelId: 'model-local',
      repositories: [{ source: 'https://git.example.com/team/web.git', branch: 'main' }],
    })

    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'PUT',
      path: '/projects/project-nexum',
      body: expect.objectContaining({ repositories: [{ source: 'https://git.example.com/team/web.git', branch: 'main' }] }),
    }))
  })

  it('loads only the selected project workspaces', async () => {
    const workspaces = await listWorkspacesRequest('project-nexum')

    expect(workspaces.items).toHaveLength(3)
    expect(workspaces.items.every((workspace) => workspace.projectId === 'project-nexum')).toBe(true)
    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'GET',
      path: '/workspaces',
      query: { projectId: 'project-nexum', page: 1, pageSize: 50 },
    }))
  })
})

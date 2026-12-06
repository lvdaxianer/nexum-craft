import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mockApiControl, mockApiTransport, resetMockApi } from '@/api/mock-api'
import { getProjectRequest } from './api'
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

  it('loads only the selected project workspaces', async () => {
    const workspaces = await listWorkspacesRequest('project-nexum')

    expect(workspaces).toHaveLength(3)
    expect(workspaces.every((workspace) => workspace.projectId === 'project-nexum')).toBe(true)
    expect(requestSpy).toHaveBeenCalledWith(expect.objectContaining({
      method: 'GET',
      path: '/workspaces',
      query: { projectId: 'project-nexum' },
    }))
  })
})

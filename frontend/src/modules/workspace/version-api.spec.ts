import { beforeEach, describe, expect, it } from 'vitest'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import {
  createWorkspaceVersionRequest,
  deleteWorkspaceVersionRequest,
  getWorkspaceDiffFileRequest,
  getWorkspaceDiffRequest,
  listWorkspaceVersionsRequest,
} from './api'

describe('workspace version API', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('lists, creates and deletes manual versions through the documented contract', async () => {
    const initial = await listWorkspaceVersionsRequest('workspace-main', 'references')
    expect(initial.items.map((item) => item.versionNo)).toEqual([2, 1])

    const created = await createWorkspaceVersionRequest('workspace-main', { scopeDir: 'references', label: '验收快照' })
    expect(created).toMatchObject({ kind: 'manual', label: '验收快照', versionNo: 3 })

    await deleteWorkspaceVersionRequest('workspace-main', created.id)
    const afterDelete = await listWorkspaceVersionsRequest('workspace-main', 'references')
    expect(afterDelete.items.some((item) => item.id === created.id)).toBe(false)
  })

  it('returns paginated file diff and content diff for current versus a version', async () => {
    const files = await getWorkspaceDiffRequest('workspace-main', { scopeDir: 'references', from: 'v1', to: 'current', page: 0, size: 50 })
    expect(files.items).toEqual(expect.arrayContaining([expect.objectContaining({ path: '需求说明.md', changeType: 'modified' })]))

    const content = await getWorkspaceDiffFileRequest('workspace-main', { scopeDir: 'references', from: 'v1', to: 'current', path: '需求说明.md' })
    expect(content).toMatchObject({ path: '需求说明.md', binary: false, fromContent: expect.stringContaining('旧流程') })
  })
})

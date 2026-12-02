import { beforeEach, describe, expect, it } from 'vitest'
import { apiClient } from './index'
import { resetMockApi } from './mock-api'
import type { ProjectRecord } from '@/modules/project/stores/project.store'
import type { WorkspaceRecord } from '@/modules/workspace/stores/workspace.store'

describe('mock api', () => {
  beforeEach(() => {
    resetMockApi()
  })

  it('authenticates a private-platform user through the same client contract', async () => {
    const user = await apiClient.post<{ username: string }>('/auth/login', { username: 'admin', password: 'demo-password' })

    expect(user.username).toBe('admin')
  })

  it('persists project creation and workspace cloning in the mock boundary', async () => {
    const project = await apiClient.post<ProjectRecord>('/projects', {
      name: '接口验收项目',
      description: '验证统一 Mock API',
      type: 'blank',
      source: '空白目录',
    })
    const projects = await apiClient.get<ProjectRecord[]>('/projects')
    const workspace = await apiClient.post<WorkspaceRecord>('/workspaces/workspace-main/clone', { name: '验收副本' })

    expect(projects[0].id).toBe(project.id)
    expect(workspace.name).toBe('验收副本')
    expect(workspace.id).not.toBe('workspace-main')
    expect(workspace.tags).toContain('克隆')
  })
})

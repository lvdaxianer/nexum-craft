import { beforeEach, describe, expect, it } from 'vitest'
import { apiClient } from './index'
import { resetMockApi } from './mock-api'
import { getCaptchaRequest, loginRequest, logoutRequest, refreshRequest, type BackendLoginResponse } from '@/modules/auth/api'
import type { PageResult } from './pagination'
import type { OrganizationUser } from '@/modules/organization/stores/organization.store'
import type { DashboardProject } from '@/modules/dashboard/stores/dashboard.store'
import type { ProjectRecord } from '@/modules/project/stores/project.store'
import type { ProjectPage } from '@/modules/project/api'
import type { WorkspaceRecord } from '@/modules/workspace/stores/workspace.store'
import { listPersonalSkillsRequest, uploadPersonalSkillResourceRequest } from '@/modules/marketplace/api'
import { syncPersonalSkillsRequest } from '@/modules/session/quick-session-api'

describe('mock api', () => {
  beforeEach(() => {
    resetMockApi()
  })

  it('returns the backend login envelope from the Mock transport', async () => {
    const response = await apiClient.post<BackendLoginResponse>('/auth/login', { username: 'admin', password: 'demo-password' })

    expect(response).toMatchObject({
      accessToken: expect.any(String),
      expiresAt: expect.any(String),
      user: {
        id: 1,
        username: 'admin',
        displayName: '平台管理员',
        departmentName: 'lvdaxianer',
        roleNames: ['平台管理员'],
      },
    })
  })

  it('supports the complete mock authentication lifecycle', async () => {
    const captcha = await getCaptchaRequest()
    const login = await loginRequest({ username: 'admin', password: 'demo-password', captchaId: captcha.captchaId, captchaCode: 'ABCD', rememberMe: false })
    const refreshed = await refreshRequest()

    expect(captcha).toMatchObject({ captchaId: expect.any(String), imageData: expect.stringContaining('data:image/svg+xml') })
    expect(refreshed).toEqual(login)
    await expect(logoutRequest()).resolves.toBeUndefined()
  })

  it('normalizes the backend login envelope into the existing page user model', async () => {
    const captcha = await getCaptchaRequest()
    const response = await loginRequest({ username: 'admin', password: 'demo-password', captchaId: captcha.captchaId, captchaCode: 'ABCD', rememberMe: false })
    const user = {
      id: String(response.user.id),
      name: response.user.displayName,
      username: response.user.username,
      roleName: response.user.roleNames[0] ?? '',
      departmentName: response.user.departmentName,
    }

    expect(user).toEqual({
      id: '1',
      name: '平台管理员',
      username: 'admin',
      roleName: '平台管理员',
      departmentName: 'lvdaxianer',
    })
  })

  it('persists project creation and workspace cloning in the mock boundary', async () => {
    const project = await apiClient.post<ProjectRecord>('/projects', {
      name: '接口验收项目',
      description: '验证统一 Mock API',
      type: 'blank',
      source: '空白目录',
      textModelId: 'model-nexum',
      multimodalModelId: 'model-local',
    })
    const projects = await apiClient.get<ProjectPage>('/projects', { query: { page: 1, size: 10, archived: false } })
    const workspace = await apiClient.post<WorkspaceRecord>('/workspaces/workspace-main/clone', { name: '验收副本' })

    expect(projects.items[0].id).toBe(project.id)
    expect(workspace.name).toBe('验收副本')
    expect(workspace.id).not.toBe('workspace-main')
    expect(workspace.tags).toContain('克隆')
  })

  it('returns explicit pagination metadata for dashboard and organization lists', async () => {
    const projects = await apiClient.get<PageResult<DashboardProject>>('/dashboard/projects', { query: { page: 1, pageSize: 2 } })
    const users = await apiClient.get<PageResult<OrganizationUser>>('/organization/users', { query: { departmentId: 'dept-lvdaxianer', page: 1, pageSize: 1 } })

    expect(projects).toMatchObject({ page: 1, pageSize: 2, total: expect.any(Number), totalPages: expect.any(Number) })
    expect(projects.items).toHaveLength(2)
    expect(users).toMatchObject({ page: 1, pageSize: 1, total: expect.any(Number), totalPages: expect.any(Number) })
    expect(users.items).toHaveLength(1)
  })

  it('updates workspace task status through cancel and retry endpoints', async () => {
    const cancelled = await apiClient.post<WorkspaceRecord>('/workspaces/workspace-auth/tasks/task-auth/cancel')
    const retried = await apiClient.post<WorkspaceRecord>('/workspaces/workspace-auth/tasks/task-auth/retry')

    expect(cancelled.agentTask?.status).toBe('cancelled')
    expect(retried.agentTask?.status).toBe('queued')
    expect(retried.agentTask?.progress).toBe(0)
  })

  it('renames one workspace through the dedicated API and keeps its identity', async () => {
    const renamed = await apiClient.patch<WorkspaceRecord>('/workspaces/workspace-main/name', { name: '重命名后的工作区' })
    const detail = await apiClient.get<WorkspaceRecord>('/workspaces/workspace-main')

    expect(renamed).toMatchObject({ id: 'workspace-main', name: '重命名后的工作区' })
    expect(detail).toMatchObject({ id: 'workspace-main', name: '重命名后的工作区' })
  })

  it('keeps personal Skill upload and per-session synchronization available in mock mode', async () => {
    const before = await syncPersonalSkillsRequest('quick-session-1')
    const uploaded = await uploadPersonalSkillResourceRequest({ file: new File(['SKILL.md'], 'my-skill.zip', { type: 'application/zip' }) })
    const after = await syncPersonalSkillsRequest('quick-session-1')
    const listed = await listPersonalSkillsRequest()

    expect(before).toMatchObject({ sessionId: 'quick-session-1', fingerprint: 'empty', changed: true })
    expect(uploaded[0]).toMatchObject({ originalFilename: 'my-skill.zip', personal: true, enabled: true })
    expect(after).toMatchObject({ sessionId: 'quick-session-1', changed: true })
    expect(listed.map((skill) => skill.id)).toContain(uploaded[0].id)
  })
})

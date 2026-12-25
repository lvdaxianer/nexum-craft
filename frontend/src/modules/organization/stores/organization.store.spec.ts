import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useOrganizationStore } from './organization.store'

describe('organization store list lifecycle', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps user rows mounted while a paginated refresh is pending', async () => {
    const store = useOrganizationStore()
    await store.loadOrganization()
    const firstUserId = store.userState[0].id
    mockApiControl.setDelay(40)

    const refresh = store.loadUsers()

    expect(store.isUsersRefreshing).toBe(true)
    expect(store.userState[0].id).toBe(firstUserId)
    await refresh
    expect(store.isUsersRefreshing).toBe(false)
    expect(store.userPage.pageSize).toBeGreaterThan(0)
  })

  it('exposes permission denial and recovers through the same retry action', async () => {
    const store = useOrganizationStore()
    mockApiControl.failNext('/organization/users', new ApiError(403, 'FORBIDDEN', '当前账号没有组织目录权限'))

    await expect(store.loadUsers()).resolves.toBe(false)
    expect(store.isPermissionDenied).toBe(true)
    expect(store.errorMessage).toContain('组织目录权限')

    await expect(store.loadUsers()).resolves.toBe(true)
    expect(store.isPermissionDenied).toBe(false)
    expect(store.errorMessage).toBe('')
  })

  it('clears the active department filter and loads users across all departments', async () => {
    const store = useOrganizationStore()
    await store.loadOrganization()
    expect(store.activeDepartmentId).toBe('dept-lvdaxianer')

    store.clearDepartmentFilter()

    expect(store.activeDepartmentId).toBe('')
    await vi.waitFor(() => expect(store.isUsersRefreshing).toBe(false))
    expect(store.userPage.total).toBe(1)
  })

  it('creates, edits and logically removes a manually added user', async () => {
    const store = useOrganizationStore()
    await store.loadOrganization()

    expect(await store.createUser({
      username: 'developer',
      password: 'Developer-Init-123',
      displayName: '开发者',
      email: 'developer@example.com',
      departmentId: 'dept-lvdaxianer',
      roleIds: ['role-admin'],
    })).toBe(true)
    const created = store.userState.find((user) => user.username === 'developer')
    expect(created?.name).toBe('开发者')

    expect(await store.updateUser(created!.id, {
      displayName: '开发成员',
      email: 'developer@example.com',
      departmentId: 'dept-lvdaxianer',
      roleIds: ['role-admin'],
    })).toBe(true)
    expect(store.userState.find((user) => user.id === created!.id)?.name).toBe('开发成员')

    expect(await store.deleteUser(created!.id)).toBe(true)
    expect(store.userState.some((user) => user.id === created!.id)).toBe(false)
  })
})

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
    expect(store.userPage.total).toBe(2)
  })
})

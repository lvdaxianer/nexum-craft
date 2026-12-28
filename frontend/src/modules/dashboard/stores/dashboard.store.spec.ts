import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useDashboardStore } from './dashboard.store'

describe('dashboard store list lifecycle', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps recent projects while dashboard pagination is refreshing', async () => {
    const store = useDashboardStore()
    const firstProjectId = store.projectsState[0].id
    mockApiControl.setDelay(40)

    const refresh = store.loadDashboard()

    expect(store.isRefreshing).toBe(true)
    expect(store.projectsState[0].id).toBe(firstProjectId)
    await refresh
    expect(store.isRefreshing).toBe(false)
    expect(store.projectPage.pageSize).toBeGreaterThan(0)
  })

  it('preserves dashboard content and exposes a retryable error', async () => {
    const store = useDashboardStore()
    const firstProjectId = store.projectsState[0].id
    mockApiControl.failNext('/dashboard/projects', new ApiError(503, 'MOCK_UNAVAILABLE', '工作台数据暂不可用'))

    await expect(store.loadDashboard()).resolves.toBe(false)
    expect(store.projectsState[0].id).toBe(firstProjectId)
    expect(store.errorMessage).toContain('工作台数据暂不可用')

    await expect(store.loadDashboard()).resolves.toBe(true)
    expect(store.errorMessage).toBe('')
  })

  it('loads dashboard modules independently and isolates an activity failure', async () => {
    const store = useDashboardStore()
    mockApiControl.failNext('/dashboard/activities', new ApiError(503, 'ACTIVITY_UNAVAILABLE', '动态暂不可用'))

    const results = await Promise.all([
      store.loadStats(),
      store.loadProjects(),
      store.loadActivities(),
    ])

    expect(results).toEqual([true, true, false])
    expect(store.projectsState.length).toBeGreaterThan(0)
    expect(store.statsError).toBe('')
    expect(store.activitiesError).toContain('动态暂不可用')
  })

  it('does not let a response finish after the dashboard was reset', async () => {
    const store = useDashboardStore()
    mockApiControl.setDelay(40)

    const refresh = store.loadProjects()
    store.reset()
    const resetProjects = [...store.projectsState]

    await expect(refresh).resolves.toBe(false)
    expect(store.projectsState).toEqual(resetProjects)
    expect(store.projectsError).toBe('')
  })

  it('refreshes one section without reloading the other sections', async () => {
    const store = useDashboardStore()
    const projectCount = store.projectCount
    const activities = [...store.activitiesState]

    await expect(store.loadProjects()).resolves.toBe(true)

    expect(store.projectCount).toBe(projectCount)
    expect(store.activitiesState).toEqual(activities)
  })
})

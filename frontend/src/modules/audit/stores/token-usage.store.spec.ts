import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useTokenUsageStore } from './token-usage.store'

describe('token usage store lifecycle', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('loads the current user summary and project ranking', async () => {
    const store = useTokenUsageStore()

    await expect(store.loadUsage({ period: 'DAY', page: 1 })).resolves.toBe(true)

    expect(store.response?.currentUser.totalTokens).toBe(3100)
    expect(store.response?.projects.items[0].projectName).toBe('Nexum Craft 平台')
    expect(store.response?.projects.items[0].rank).toBe(1)
  })

  it('keeps the previous ranking visible while refreshing and recovers after an error', async () => {
    const store = useTokenUsageStore()
    await store.loadUsage({ period: 'DAY', page: 1 })

    mockApiControl.setDelay(40)
    const refresh = store.loadUsage({ period: 'MONTH', page: 1 })
    expect(store.isRefreshing).toBe(true)
    expect(store.response?.period).toBe('DAY')
    await refresh
    const previousResponse = store.response

    mockApiControl.failNext('/audit/token-usage', new ApiError(503, 'MOCK_UNAVAILABLE', 'Token 统计暂不可用'))
    await expect(store.loadUsage({ period: 'YEAR', page: 1 })).resolves.toBe(false)
    expect(store.response).toBe(previousResponse)
    expect(store.errorMessage).toContain('Token 统计暂不可用')

    await expect(store.retry()).resolves.toBe(true)
    expect(store.errorMessage).toBe('')
  })
})

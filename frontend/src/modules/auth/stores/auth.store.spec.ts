import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { ApiError } from '@/api/client'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { useAuthStore } from './auth.store'
import * as authApi from '../api'

describe('auth store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    resetMockApi()
    apiClient.setAccessToken(null)
    window.localStorage.clear()
  })

  it('stores the access token after login and clears the session on logout', async () => {
    const store = useAuthStore()

    await store.login({ username: 'admin', password: 'demo-password', captchaId: 'mock-captcha', captchaCode: 'ABCD', rememberMe: false })

    expect(store.isAuthenticated).toBe(true)
    expect(apiClient.getAccessToken()).toBe('mock-access-token')
    expect(store.currentUser?.permissionCodes).toContain('menu:dashboard')
    expect(store.isSuperAdmin).toBe(true)
    expect(store.hasMenuPermission('menu:settings')).toBe(true)

    await store.logout()

    expect(store.isAuthenticated).toBe(false)
    expect(apiClient.getAccessToken()).toBeNull()
  })

  it('restores a mock session once during router initialization', async () => {
    window.localStorage.setItem('nexum-craft.mock-user', JSON.stringify({
      id: '1', name: '林墨', username: 'admin', roleName: '平台管理员', departmentName: '研发中心',
    }))
    const store = useAuthStore()

    await expect(store.initialize()).resolves.toBe(true)
    await expect(store.initialize()).resolves.toBe(true)
    expect(store.isInitialized).toBe(true)
  })

  it('clears the local session when logout transport fails', async () => {
    const store = useAuthStore()
    await store.login({ username: 'admin', password: 'demo-password', captchaId: 'mock-captcha', captchaCode: 'ABCD', rememberMe: false })
    mockApiControl.failNext('/auth/logout', new ApiError(503, 'NETWORK_ERROR', 'network unavailable'))

    await expect(store.logout()).resolves.toBeUndefined()
    expect(store.isAuthenticated).toBe(false)
    expect(apiClient.getAccessToken()).toBeNull()
  })

  it('clears the stale session and invokes login recovery after authentication loss', async () => {
    const store = useAuthStore()
    await store.login({ username: 'admin', password: 'demo-password', captchaId: 'mock-captcha', captchaCode: 'ABCD', rememberMe: false })
    const navigateToLogin = vi.fn()
    store.setAuthenticationLossNavigation(navigateToLogin)

    apiClient.notifyAuthenticationLost()

    expect(store.isAuthenticated).toBe(false)
    expect(apiClient.getAccessToken()).toBeNull()
    expect(navigateToLogin).toHaveBeenCalledOnce()
  })

  it('refreshes the current user personal Skill version without replacing the access token', async () => {
    const store = useAuthStore()
    await store.login({ username: 'admin', password: 'demo-password', captchaId: 'mock-captcha', captchaCode: 'ABCD', rememberMe: false })
    const accessToken = apiClient.getAccessToken()
    vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      ...store.currentUser!,
      personalSkillVersion: 7,
    })

    await expect(store.refreshCurrentUser()).resolves.toMatchObject({ personalSkillVersion: 7 })

    expect(store.currentUser?.personalSkillVersion).toBe(7)
    expect(apiClient.getAccessToken()).toBe(accessToken)
  })


  it('shares a single in-flight request across concurrent refreshCurrentUser calls', async () => {
    const store = useAuthStore()
    store.currentUser = {
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 1,
    }
    let resolveMe: ((user: NonNullable<typeof store.currentUser>) => void) | undefined
    const deferred = new Promise<NonNullable<typeof store.currentUser>>((resolve) => { resolveMe = resolve })
    const meSpy = vi.spyOn(authApi, 'meRequest').mockReturnValue(deferred)

    const first = store.refreshCurrentUser()
    const second = store.refreshCurrentUser()
    expect(meSpy).toHaveBeenCalledTimes(1)
    resolveMe?.({ ...store.currentUser!, personalSkillVersion: 9 })
    await expect(Promise.all([first, second])).resolves.toHaveLength(2)
    expect(store.currentUser?.personalSkillVersion).toBe(9)

    meSpy.mockResolvedValueOnce({ ...store.currentUser!, personalSkillVersion: 10 })
    await store.refreshCurrentUser()
    expect(meSpy).toHaveBeenCalledTimes(2)
  })
})

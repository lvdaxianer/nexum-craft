import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { apiClient, isHttpApiMode } from '@/api'
import { loginRequest, logoutRequest, meRequest, refreshRequest, normalizeAuthUser, type AuthUser, type LoginPayload } from '../api'
import { useDashboardStore } from '@/modules/dashboard/stores/dashboard.store'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { useSessionStore } from '@/modules/session/stores/session.store'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'

const AUTH_STORAGE_KEY = 'nexum-craft.mock-user'
const SUPER_ADMIN_ROLE_CODE = 'platform-admin'

function readStoredUser(): AuthUser | null {
  if (isHttpApiMode || typeof window === 'undefined') return null

  const value = window.localStorage.getItem(AUTH_STORAGE_KEY)
  if (!value) return null

  try {
    const storedUser = JSON.parse(value) as AuthUser
    return {
      ...storedUser,
      roleCodes: storedUser.roleCodes ?? (storedUser.roleName === '平台管理员' ? [SUPER_ADMIN_ROLE_CODE] : []),
      permissionCodes: storedUser.permissionCodes ?? [],
    }
  } catch {
    window.localStorage.removeItem(AUTH_STORAGE_KEY)
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const currentUser = shallowRef<AuthUser | null>(readStoredUser())
  const isSubmitting = shallowRef(false)
  const isLoggingOut = shallowRef(false)
  const isInitialized = shallowRef(false)
  let initializationPromise: Promise<boolean> | null = null
  let refreshCurrentUserPromise: Promise<AuthUser> | null = null
  let authenticationLossNavigation: (() => void) | null = null

  const isAuthenticated = computed(() => currentUser.value !== null)
  const isSuperAdmin = computed(() => currentUser.value?.roleCodes?.includes(SUPER_ADMIN_ROLE_CODE) ?? false)

  /**
   * 判断当前用户是否拥有指定叶子菜单权限。
   * @param permissionCode 菜单权限编码
   * @return 是否拥有权限
   * @author lvdaxianer@yeah.net
   * @date 2026-12-17
   */
  function hasMenuPermission(permissionCode: string): boolean {
    return isSuperAdmin.value || (currentUser.value?.permissionCodes.includes(permissionCode) ?? false)
  }

  function clearSession() {
    apiClient.setAccessToken(null)
    currentUser.value = null
    useDashboardStore().reset()
    useProjectStore().reset()
    useSessionStore().reset()
    useWorkspaceStore().reset()
    if (!isHttpApiMode) window.localStorage.removeItem(AUTH_STORAGE_KEY)
  }

  /**
   * 清理失效会话并通知应用恢复到登录入口。
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-17
   */
  function handleAuthenticationLost() {
    clearSession()
    isInitialized.value = true
    authenticationLossNavigation?.()
  }

  /**
   * 设置认证失效后的页面导航处理器。
   * @param navigate 认证失效后的导航函数，传入 null 表示清理
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-17
   */
  function setAuthenticationLossNavigation(navigate: (() => void) | null) {
    authenticationLossNavigation = navigate
  }

  apiClient.setAuthenticationLostHandler(handleAuthenticationLost)

  function applySession(response: Awaited<ReturnType<typeof loginRequest>>) {
    apiClient.setAccessToken(response.accessToken)
    currentUser.value = normalizeAuthUser(response)
    if (!isHttpApiMode) window.localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(currentUser.value))
  }

  apiClient.setRefreshHandler(async () => {
    try {
      const response = await refreshRequest()
      applySession(response)
      return response.accessToken
    } catch {
      clearSession()
      return null
    }
  })

  async function login(payload: LoginPayload) {
    isSubmitting.value = true

    try {
      clearSession()
      const response = await loginRequest(payload)
      applySession(response)
      isInitialized.value = true
    } finally {
      isSubmitting.value = false
    }
  }

  async function refreshSession() {
    try {
      const response = await refreshRequest()
      applySession(response)
      return true
    } catch {
      clearSession()
      return false
    }
  }

  /**
   * 从服务端刷新当前用户摘要，保留现有访问令牌和登录态。
   *
   * @return 最新用户摘要
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  function refreshCurrentUser(): Promise<AuthUser> {
    // 并发调用复用同一个进行中请求，避免同一次会话切换重复请求 /auth/me。
    if (refreshCurrentUserPromise) return refreshCurrentUserPromise
    refreshCurrentUserPromise = fetchCurrentUserSummary().finally(() => {
      refreshCurrentUserPromise = null
    })
    return refreshCurrentUserPromise
  }

  /**
   * 执行用户摘要拉取与本地状态合并，由 refreshCurrentUser 统一做单飞复用。
   *
   * @returns 最新用户摘要
   * @author lvdaxianer@yeah.net
   * @date 2026-12-29
   */
  async function fetchCurrentUserSummary(): Promise<AuthUser> {
    const user = await meRequest()
    currentUser.value = user
    if (!isHttpApiMode) {
      // Mock 模式也持久化最新摘要，保证刷新后的版本与当前登录态一致。
      window.localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(user))
    }
    return user
  }

  async function initialize() {
    if (isInitialized.value) return isAuthenticated.value
    if (initializationPromise) return initializationPromise

    initializationPromise = (async () => {
      if (!isHttpApiMode) {
        isInitialized.value = true
        return isAuthenticated.value
      }

      const restored = await refreshSession()
      isInitialized.value = true
      return restored
    })().finally(() => {
      initializationPromise = null
    })

    return initializationPromise
  }

  async function logout() {
    if (isLoggingOut.value) return
    isLoggingOut.value = true

    try {
      if (apiClient.getAccessToken() || currentUser.value) await logoutRequest()
    } catch {
      // 本地会话必须清理，避免服务端网络异常让用户继续停留在受保护页面。
    } finally {
      clearSession()
      isInitialized.value = true
      isLoggingOut.value = false
    }
  }

  return {
    currentUser,
    isAuthenticated,
    isSuperAdmin,
    hasMenuPermission,
    setAuthenticationLossNavigation,
    isSubmitting,
    isLoggingOut,
    isInitialized,
    initialize,
    login,
    refreshCurrentUser,
    refreshSession,
    logout,
  }
})

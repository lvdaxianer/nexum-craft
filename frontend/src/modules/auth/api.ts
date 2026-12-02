import { apiClient } from '@/api'

export interface LoginPayload {
  username: string
  password: string
}

export interface AuthUser {
  id: string
  name: string
  username: string
  roleName: string
  departmentName: string
}

export interface BackendUserSummary {
  id: number
  username: string
  displayName: string
  departmentName: string
  roleNames: string[]
}

export interface BackendLoginResponse {
  accessToken: string
  expiresAt: string
  user: BackendUserSummary
}

/**
 * 将后端登录响应归一化为页面使用的用户摘要。
 * @param response 后端登录响应
 * @return 页面用户摘要
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function normalizeAuthUser(response: BackendLoginResponse): AuthUser {
  return {
    id: String(response.user.id),
    name: response.user.displayName,
    username: response.user.username,
    roleName: response.user.roleNames[0] ?? '',
    departmentName: response.user.departmentName,
  }
}

/**
 * 通过统一 API Client 执行平台登录。
 * @param payload 登录凭据
 * @return 登录用户
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export async function loginRequest(payload: LoginPayload): Promise<AuthUser> {
  const response = await apiClient.post<BackendLoginResponse, LoginPayload>('/auth/login', payload)
  return normalizeAuthUser(response)
}

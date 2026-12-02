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

/**
 * 通过统一 API Client 执行平台登录。
 * @param payload 登录凭据
 * @return 登录用户
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function loginRequest(payload: LoginPayload): Promise<AuthUser> {
  return apiClient.post<AuthUser, LoginPayload>('/auth/login', payload)
}

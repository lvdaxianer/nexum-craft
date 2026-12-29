import { apiClient } from '@/api'
import { encryptPasswordWithCurrentKey } from '@/api/password-crypto'

export interface LoginPayload {
  username: string
  password: string
  captchaId: string
  captchaCode: string
  rememberMe: boolean
}

export interface CaptchaResponse {
  captchaId: string
  imageData: string
  expiresAt: string
}

export interface AuthUser {
  id: string
  name: string
  username: string
  email?: string
  roleName: string
  departmentName: string
  roleCodes?: string[]
  permissionCodes: string[]
  personalSkillVersion?: number
}

export interface BackendUserSummary {
  id: string
  username: string
  displayName: string
  email?: string | null
  departmentName: string
  roleCodes?: string[]
  roleNames: string[]
  permissionCodes?: string[]
  personalSkillVersion?: number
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
    email: response.user.email ?? '',
    roleName: response.user.roleNames[0] ?? '',
    departmentName: response.user.departmentName,
    roleCodes: [...(response.user.roleCodes ?? [])],
    permissionCodes: [...(response.user.permissionCodes ?? [])],
    personalSkillVersion: Number(response.user.personalSkillVersion ?? 1),
  }
}

/**
 * 获取登录验证码。
 * @return 验证码挑战
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export async function getCaptchaRequest(): Promise<CaptchaResponse> {
  return apiClient.get<CaptchaResponse>('/auth/captcha', { skipAuth: true, skipRefresh: true })
}

/**
 * 通过统一 API Client 执行平台登录。
 * @param payload 登录凭据与验证码
 * @return 后端登录响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export async function loginRequest(payload: LoginPayload): Promise<BackendLoginResponse> {
  const { password, ...request } = payload
  return apiClient.post<BackendLoginResponse>('/auth/login', {
    ...request,
    password: await encryptPasswordWithCurrentKey(password),
  }, { skipAuth: true, skipRefresh: true })
}

/**
 * 使用 HttpOnly Refresh Token 恢复当前会话。
 * @return 后端刷新响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export async function refreshRequest(): Promise<BackendLoginResponse> {
  return apiClient.post<BackendLoginResponse>('/auth/refresh', undefined, { skipAuth: true, skipRefresh: true })
}

/**
 * 查询当前访问令牌对应的用户摘要。
 * @return 当前用户摘要
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export async function meRequest(): Promise<AuthUser> {
  // 用户摘要属于后台静默刷新，禁止弹全屏 Loading 遮罩打断会话切换与阅读。
  const response = await apiClient.get<BackendUserSummary>('/auth/me', { skipRefresh: false, skipGlobalLoading: true })
  return normalizeAuthUser({ accessToken: '', expiresAt: '', user: response })
}

/**
 * 撤销当前会话并清理服务端 Refresh Cookie。
 * @return 无正文响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export async function logoutRequest(): Promise<void> {
  await apiClient.post<void>('/auth/logout', undefined, { skipRefresh: true })
}

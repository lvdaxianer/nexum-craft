import { apiClient } from '@/api'
import { createChatProtocolAdapter, summarizePermissionRules } from 'nexum-ai/surface-adapter'
import type { ChatPermissionMode, ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { translate } from '@/i18n'

const PLATFORM_AUTHENTICATION_REQUIRED_STATUS = 401

type PermissionRule = {
  id: string
  scope: string
  resource: string
  effect: string
}

type PermissionPolicyPayload = {
  rules: PermissionRule[]
}

/** 主会话历史消息每页加载条数上限，降低首屏与终态刷新的传输和渲染开销。 */
export const CHAT_HISTORY_PAGE_SIZE = 15

const ANY_TOOL_ACTION = '*'
const DANGEROUS_ASK_RESOURCES = ['rm *', 'sudo *', 'mv *', 'dd *', 'chmod *', 'chown *']

/** 为 Nexum bridge 请求附加当前平台登录态。 */
export function createAuthenticatedFetch(fetcher: typeof fetch = fetch): typeof fetch {
  return async (input, init) => {
    const token = apiClient.getAccessToken()
    const firstInput = cloneRequestInput(input)
    const retryInput = cloneRequestInput(input)
    const response = await fetcher(firstInput, createAuthenticatedInit(input, init, token))
    if (!isPlatformAuthenticationFailure(response) || !token) return response

    const refreshedToken = await refreshAuthenticatedRequest()
    if (!refreshedToken) return response
    const retriedResponse = await fetcher(retryInput, createAuthenticatedInit(input, init, refreshedToken))
    if (isPlatformAuthenticationFailure(retriedResponse)) apiClient.notifyAuthenticationLost()
    return retriedResponse
  }
}

/**
 * 只把平台用户认证边界的 401 视为登录态失效候选。
 * Runtime 401 已由 Backend bridge 转换为 503，403/5xx 也不能清理平台会话。
 *
 * @param response bridge HTTP 响应
 * @return 是否需要进入平台会话刷新流程
 */
function isPlatformAuthenticationFailure(response: Response): boolean {
  return response.status === PLATFORM_AUTHENTICATION_REQUIRED_STATUS
}

/**
 * 将刷新异常降级为原始 401，避免 Nexum 请求丢失可识别的认证响应。
 * @return 新 Access Token，刷新异常时返回 null
 * @author lvdaxianer@yeah.net
 * @date 2026-12-12
 */
async function refreshAuthenticatedRequest(): Promise<string | null> {
  try {
    return await apiClient.refreshForAuthenticatedRequest()
  } catch {
    return null
  }
}

/**
 * 创建保留原请求头并覆盖平台认证头的 Fetch 配置。
 * @param input 原始 Fetch 输入
 * @param init 原始 Fetch 配置
 * @param token 待注入的 Access Token
 * @return 可重放的 Fetch 配置
 * @author lvdaxianer@yeah.net
 * @date 2026-12-12
 */
function createAuthenticatedInit(input: RequestInfo | URL, init: RequestInit | undefined, token: string | null): RequestInit {
  const headers = new Headers(input instanceof Request ? input.headers : undefined)
  new Headers(init?.headers).forEach((value, key) => headers.set(key, value))
  if (token) headers.set('Authorization', `Bearer ${token}`)
  return { ...init, headers }
}

/**
 * 在首次请求前复制 Request，确保 401 后可以重新发送请求体。
 * @param input 原始 Fetch 输入
 * @return 可用于一次重试的 Fetch 输入
 * @author lvdaxianer@yeah.net
 * @date 2026-12-12
 */
function cloneRequestInput(input: RequestInfo | URL): RequestInfo | URL {
  return input instanceof Request ? input.clone() : input
}

/** 创建带平台认证的 Chat Protocol adapter，并覆盖权限策略请求边界。 */
export function createAuthenticatedChatAdapter(
  baseUrl: string,
  fetcher: typeof fetch = fetch,
): ChatProtocolAdapter {
  const authenticatedFetch = createAuthenticatedFetch(fetcher)
  const adapter = createChatProtocolAdapter({ baseUrl, fetch: authenticatedFetch })
  const normalizedBaseUrl = baseUrl.replace(/\/$/, '')

  return {
    ...adapter,
    loadHistory: (input) => adapter.loadHistory({
      ...input,
      limit: input.limit === undefined
        ? CHAT_HISTORY_PAGE_SIZE
        : Math.min(input.limit, CHAT_HISTORY_PAGE_SIZE),
    }),
    loadPermissionMode: (sessionID) => loadPermissionMode(normalizedBaseUrl, authenticatedFetch, sessionID),
    applyPermissionMode: (input) => applyPermissionMode(normalizedBaseUrl, authenticatedFetch, input.sessionID, input.mode),
  }
}

async function loadPermissionMode(baseUrl: string, fetcher: typeof fetch, sessionID: string) {
  const query = sessionID ? `?sessionID=${encodeURIComponent(sessionID)}` : ''
  const data = await requestPolicy<PermissionPolicyPayload>(fetcher, `${baseUrl}/api/nexum/permission/policy${query}`)
  return summarizePermissionRules(data.rules)
}

async function applyPermissionMode(
  baseUrl: string,
  fetcher: typeof fetch,
  sessionID: string,
  mode: ChatPermissionMode,
): Promise<void> {
  const query = sessionID ? `?sessionID=${encodeURIComponent(sessionID)}` : ''
  const data = await requestPolicy<PermissionPolicyPayload>(fetcher, `${baseUrl}/api/nexum/permission/policy${query}`)
  const globalRules = data.rules.filter((rule) => rule.scope === 'global')

  await Promise.all(globalRules.map((rule) => requestPolicy(
    fetcher,
    `${baseUrl}/api/nexum/permission/policy/${encodeURIComponent(rule.id)}`,
    { method: 'DELETE' },
  )))

  if (mode !== 'ask') {
    await createPermissionPolicyRule(baseUrl, fetcher, ANY_TOOL_ACTION, 'allow')
  }
  if (mode === 'balanced') {
    await Promise.all(DANGEROUS_ASK_RESOURCES.map((resource) => createPermissionPolicyRule(baseUrl, fetcher, resource, 'ask')))
  }
}

async function createPermissionPolicyRule(
  baseUrl: string,
  fetcher: typeof fetch,
  resource: string,
  effect: string,
): Promise<void> {
  await requestPolicy(fetcher, `${baseUrl}/api/nexum/permission/policy`, {
    method: 'POST',
    body: JSON.stringify({
      action: ANY_TOOL_ACTION,
      resource,
      effect,
      scope: 'global',
    }),
  })
}

async function requestPolicy<T>(fetcher: typeof fetch, url: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  if (!headers.has('content-type')) headers.set('content-type', 'application/json')
  const response = await fetcher(url, { ...init, headers })
  const payload = await response.json().catch(() => undefined) as { data?: T; message?: string } | undefined
  if (!response.ok) throw new Error(payload?.message ?? translate('cp.policyFailed'))
  if (payload?.data === undefined) throw new Error(translate('cp.policyNoData'))
  return payload.data
}

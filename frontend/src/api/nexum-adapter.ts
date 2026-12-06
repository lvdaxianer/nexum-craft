import { apiClient } from '@/api'
import { createChatProtocolAdapter, summarizePermissionRules } from 'nexum-ai/surface-adapter'
import type { ChatPermissionMode, ChatProtocolAdapter } from 'nexum-ai/chat-surface'

type PermissionRule = {
  id: string
  scope: string
  resource: string
  effect: string
}

type PermissionPolicyPayload = {
  rules: PermissionRule[]
}

const ANY_TOOL_ACTION = '*'
const DANGEROUS_ASK_RESOURCES = ['rm *', 'sudo *', 'mv *', 'dd *', 'chmod *', 'chown *']

/** 为 Nexum bridge 请求附加当前平台登录态。 */
export function createAuthenticatedFetch(fetcher: typeof fetch = fetch): typeof fetch {
  return (input, init) => {
    const headers = new Headers(init?.headers)
    const token = apiClient.getAccessToken()
    if (token) headers.set('Authorization', `Bearer ${token}`)
    return fetcher(input, { ...init, headers })
  }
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
  if (!response.ok) throw new Error(payload?.message ?? '权限策略请求失败')
  if (payload?.data === undefined) throw new Error('权限策略响应缺少数据')
  return payload.data
}

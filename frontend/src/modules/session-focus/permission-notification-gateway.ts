import { resolveNexumBaseUrl } from '@/api/nexum-url'
import { createAuthenticatedFetch } from '@/api/nexum-adapter'
import { PERMISSION_GATEWAY_TIMEOUT_MS } from './constants'
import type { MonitorTarget } from './types'

export interface PendingPermissionInfo {
  readonly requestID: string
  readonly action: string
  readonly resource: string
  readonly reason: string
}

export interface PendingPermissionQueryOptions {
  readonly fetcher?: typeof fetch
  readonly timeoutMs?: number
  readonly signal?: AbortSignal
}

/**
 * 查询指定会话在 Runtime 中仍处于 pending 的权限请求（GET /api/nexum/session/{id}/permission）。
 *
 * 经 Spring 会话桥接与平台认证转发，非 2xx 或非法 envelope 一律抛异常，
 * 调用方据此区分「无 pending」与「查询失败」，避免网络抖动时误清待通知批次。
 *
 * @param target 会话监控目标（决定走工作区还是快速会话桥接）
 * @param sessionId 桥接路径使用的会话 ID（工作区传 Runtime sessionId，快速会话可传平台 ID）
 * @param options 可选 fetch 覆盖、超时毫秒数与外部取消信号
 * @returns 规范化后的 pending 授权请求数组
 * @throws Error 下游返回非成功状态、非法响应结构或请求超时取消
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export async function listSessionPendingPermissions(
  target: MonitorTarget,
  sessionId: string,
  options: PendingPermissionQueryOptions = {},
): Promise<PendingPermissionInfo[]> {
  const baseUrl = permissionBridgeBaseUrl(target)
  const url = `${baseUrl}/api/nexum/session/${encodeURIComponent(sessionId)}/permission`
  const fetcher = createAuthenticatedFetch(options.fetcher ?? globalThis.fetch)
  const payload = await requestPermissionList(url, fetcher, options)
  return parsePendingList(payload)
}

/**
 * 按目标来源计算 Spring 会话桥接的基础 URL（与 session/api.ts 中 adapter 基础地址完全一致）。
 *
 * @param target 会话监控目标
 * @returns 解析后的绝对桥接 URL
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function permissionBridgeBaseUrl(target: MonitorTarget): string {
  // 工作区桥接挂在 session/nexum 下，快速会话桥接挂在会话 nexum 下
  if (target.kind === 'WORKSPACE') {
    return resolveNexumBaseUrl(`/api/v1/workspaces/${encodeURIComponent(target.workspaceId)}/session/nexum`)
  }
  return resolveNexumBaseUrl(`/api/v1/sessions/${encodeURIComponent(target.conversationSessionId)}/nexum`)
}

/**
 * 在超时与外部取消控制下执行 GET 请求并读取 JSON。
 *
 * @param url 目标完整 URL
 * @param fetcher 已注入认证与 401 刷新的 fetch
 * @param options 超时与外部 signal 配置
 * @returns 解析后的 JSON 数据
 * @throws Error 响应非 2xx 或请求被中断
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function requestPermissionList(
  url: string,
  fetcher: typeof fetch,
  options: PendingPermissionQueryOptions,
): Promise<unknown> {
  const controller = new AbortController()
  // 未指定有效正数超时时使用默认 2500ms，避免悬挂请求堆积
  const timeoutMs = options.timeoutMs && options.timeoutMs > 0 ? options.timeoutMs : PERMISSION_GATEWAY_TIMEOUT_MS
  const timer = setTimeout(() => controller.abort(new Error('PERMISSION_QUERY_TIMEOUT')), timeoutMs)
  const externalSignal = options.signal
  const abortFromExternal = () => controller.abort(externalSignal?.reason)
  // 外部信号已取消时立即联动，否则监听一次性 abort
  if (externalSignal?.aborted) controller.abort(externalSignal.reason)
  else externalSignal?.addEventListener('abort', abortFromExternal, { once: true })
  try {
    const response = await fetcher(url, { method: 'GET', signal: controller.signal })
    // 非 2xx 明确抛错，交由上层区分查询失败与无 pending
    if (!response.ok) throw new Error(`PERMISSION_QUERY_HTTP_${response.status}`)
    return await response.json()
  } finally {
    clearTimeout(timer)
    externalSignal?.removeEventListener('abort', abortFromExternal)
  }
}

/**
 * 解析 envelope data 数组为规范 PendingPermissionInfo 列表。
 *
 * @param payload 原始响应 JSON
 * @returns 非空 requestID 的权限请求列表
 * @throws Error data 不是数组时抛出结构错误
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function parsePendingList(payload: unknown): PendingPermissionInfo[] {
  // 只接受 envelope 下 data 为数组的响应，其余一律视为异常结构
  const data = typeof payload === 'object' && payload !== null ? (payload as { data?: unknown }).data : undefined
  if (!Array.isArray(data)) throw new Error('PERMISSION_QUERY_INVALID_ENVELOPE')
  const result: PendingPermissionInfo[] = []
  // 逐项清洗，跳过空 id 或非对象脏数据，避免脏项触发无效通知
  for (const item of data) {
    const normalized = normalizePendingItem(item)
    if (normalized) result.push(normalized)
  }
  return result
}

/**
 * 将单条权限记录规范化为 requestID 字段（兼容 GET 列表的 id 与部分事件负载的 requestID）。
 *
 * @param item 原始数组元素
 * @returns 合法权限信息或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function normalizePendingItem(item: unknown): PendingPermissionInfo | undefined {
  if (typeof item !== 'object' || item === null) return undefined
  const row = item as Record<string, unknown>
  const requestID = typeof row.id === 'string' && row.id.trim() ? row.id
    : typeof row.requestID === 'string' ? row.requestID.trim() : ''
  // 无有效请求标识的记录无法去重或定位审批卡片，直接忽略
  if (!requestID) return undefined
  return {
    requestID,
    action: typeof row.action === 'string' ? row.action : '',
    resource: typeof row.resource === 'string' ? row.resource : '',
    reason: typeof row.reason === 'string' ? row.reason : '',
  }
}

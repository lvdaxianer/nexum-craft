import {
  MONITOR_STATUS,
  QUICK_TARGET_PREFIX,
  TARGET_ID_PATTERN,
  WORKSPACE_TARGET_PREFIX,
} from './constants'

export type SessionMonitorKind = 'WORKSPACE' | 'QUICK'
export type SessionMonitorStatus = (typeof MONITOR_STATUS)[keyof typeof MONITOR_STATUS]

export interface SessionMonitorItem {
  key: string
  kind: SessionMonitorKind
  projectId: string | null
  workspaceId: string | null
  conversationSessionId: string | null
  title: string
  status: SessionMonitorStatus
  progressText: string
  pendingCount: number
  taskStartedAt: string | null
  updatedAt: string
  lastSequence: number
  stale: boolean
}

export interface SessionMonitorPage {
  items: SessionMonitorItem[]
  page: number
  pageSize: number
  hasNext: boolean
  recentItems?: SessionMonitorItem[]
}

export type MonitorTarget =
  | { kind: 'WORKSPACE'; workspaceId: string; projectId?: string }
  | { kind: 'QUICK'; conversationSessionId: string }

/**
 * 将监控目标格式化为稳定监控目标键（`workspace:<id>` 或 `quick:<id>`）。
 *
 * @param target 会话目标描述
 * @returns `workspace:<id>` 或 `quick:<id>`
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function formatFocusTarget(target: MonitorTarget): string {
  return target.kind === 'WORKSPACE'
    ? `${WORKSPACE_TARGET_PREFIX}${target.workspaceId}`
    : `${QUICK_TARGET_PREFIX}${target.conversationSessionId}`
}

/**
 * 严格解析监控目标键；ID 段只允许字母数字开头加字母数字/下划线/短横线（兼容 UUID 与 mock slug），拒绝斜杠、空格与尖括号。
 *
 * @param raw 地址栏原始参数值
 * @returns 校验通过的会话目标或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function parseFocusTarget(raw: string | null | undefined): MonitorTarget | undefined {
  if (!raw) return undefined
  if (raw.startsWith(WORKSPACE_TARGET_PREFIX)) return parseWorkspacePart(raw.slice(WORKSPACE_TARGET_PREFIX.length))
  if (raw.startsWith(QUICK_TARGET_PREFIX)) return parseQuickPart(raw.slice(QUICK_TARGET_PREFIX.length))
  return undefined
}

/**
 * 从后端监控行提取打开聊天所需的会话目标，并校验对应来源 ID 合法性。
 *
 * @param item 后端返回的监控行
 * @returns 会话目标或 undefined（字段缺失/非法时）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function targetFromMonitorItem(item: SessionMonitorItem): MonitorTarget | undefined {
  // 工作区会话必须使用真实 workspaceId，不混入快速会话字段。
  if (item.kind === 'WORKSPACE' && item.workspaceId && TARGET_ID_PATTERN.test(item.workspaceId)) {
    return item.projectId
      ? { kind: 'WORKSPACE', workspaceId: item.workspaceId, projectId: item.projectId }
      : { kind: 'WORKSPACE', workspaceId: item.workspaceId }
  }
  // 快速会话使用平台 conversationSessionId，由快速桥接映射 Runtime ID。
  if (item.kind === 'QUICK' && item.conversationSessionId && TARGET_ID_PATTERN.test(item.conversationSessionId)) {
    return { kind: 'QUICK', conversationSessionId: item.conversationSessionId }
  }
  return undefined
}

/**
 * 校验工作区段 UUID 并构造目标。
 *
 * @param id 参数中的 ID 段
 * @returns 工作区目标或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function parseWorkspacePart(id: string): MonitorTarget | undefined {
  return TARGET_ID_PATTERN.test(id) ? { kind: 'WORKSPACE', workspaceId: id } : undefined
}

/**
 * 校验快速会话段 UUID 并构造目标。
 *
 * @param id 参数中的 ID 段
 * @returns 快速会话目标或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function parseQuickPart(id: string): MonitorTarget | undefined {
  return TARGET_ID_PATTERN.test(id) ? { kind: 'QUICK', conversationSessionId: id } : undefined
}

/**
 * 根据会话目标计算平台已有的完整会话页路由位置（不进入任何抽屉参数）。
 *
 * @param target 会话目标（工作区或快速会话）
 * @returns 可传给 router.push / router.replace 的路由位置对象
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
export function sessionRouteLocation(target: MonitorTarget): { path: string; query?: Record<string, string> } {
  // 工作区会话进入现有工作区会话工作台路由
  if (target.kind === 'WORKSPACE') {
    return { path: `/workspaces/${encodeURIComponent(target.workspaceId)}/session` }
  }
  // 快速会话进入会话模式页并用 session query 选中对应会话
  return { path: '/sessions', query: { session: target.conversationSessionId } }
}

/**
 * 从当前路由信息解析正在完整展示的会话目标（用于当前行高亮与最近打开记录）。
 *
 * @param path 当前路由 path
 * @param routeName 当前路由 name
 * @param sessionQuery 当前 route.query.session 原始值
 * @returns 匹配完整会话页时返回目标，否则 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
export function resolveRouteSessionTarget(
  path: string, routeName: unknown, sessionQuery: unknown,
): MonitorTarget | undefined {
  const workspaceMatch = path.match(/\/workspaces\/([^/]+)\/session$/)
  // 兼容 /workspaces/:id/session 与 /projects/:id/workspaces/:wsId/session 两种工作台地址
  if (workspaceMatch?.[1] && TARGET_ID_PATTERN.test(workspaceMatch[1])) {
    return { kind: 'WORKSPACE', workspaceId: workspaceMatch[1] }
  }
  // 独立快速会话页必须显式携带合法的 session query
  if ((routeName === 'sessions' || path === '/sessions') && typeof sessionQuery === 'string'
    && TARGET_ID_PATTERN.test(sessionQuery)) {
    return { kind: 'QUICK', conversationSessionId: sessionQuery }
  }
  return undefined
}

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
 * 将监控目标格式化为 URL focusSession 参数值。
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
 * 严格解析 URL focusSession 参数；ID 段只允许字母数字开头加字母数字/下划线/短横线（兼容 UUID 与 mock slug），拒绝斜杠、空格与尖括号。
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

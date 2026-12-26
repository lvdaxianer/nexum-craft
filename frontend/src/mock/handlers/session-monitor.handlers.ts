import type { ApiRequest } from '@/api/client'
import { MONITOR_MAX_ITEMS, MONITOR_RECENT_QUERY_LIMIT } from '@/modules/session-focus/constants'
import type { SessionMonitorItem, SessionMonitorPage, SessionMonitorStatus } from '@/modules/session-focus/types'
import type { MockDatabase, MockRoute } from './core.handlers'

const PRIORITY_MAP: Record<SessionMonitorStatus, number> = {
  WAITING_APPROVAL: 0,
  WAITING_QUESTION: 1,
  RUNNING: 2,
  FAILED: 3,
  COMPLETED: 4,
  CANCELLED: 4,
  IDLE: 5,
}

const STATUS_PROGRESS: Record<SessionMonitorStatus, string> = {
  WAITING_APPROVAL: '等待批准执行命令后继续',
  WAITING_QUESTION: '等待确认环境选项',
  RUNNING: '正在处理当前任务与工具调用',
  FAILED: '任务执行失败，可打开查看详情',
  COMPLETED: '本轮任务已完成',
  CANCELLED: '任务已取消',
  IDLE: '最近活跃会话',
}

/**
 * 创建跨来源会话监控 mock 路由，使 Vitest/Playwright mock 模式下监控 Store 可直接读取。
 *
 * @returns Mock 路由数组
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createSessionMonitorHandlers(): MockRoute[] {
  return [{ method: 'GET', pattern: /^\/session-monitors$/, handler: handleListSessionMonitors }]
}

/**
 * 聚合 mock 数据库中未归档工作区与活动快速会话并模拟优先级排序分页。
 *
 * @param request Mock 请求（query 支持 page/size）
 * @param database Mock 数据库
 * @returns 监控分页响应数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleListSessionMonitors(request: ApiRequest, database: MockDatabase): SessionMonitorPage {
  const page = Math.max(0, Math.trunc(Number(request.query?.page ?? 0)) || 0)
  const size = Math.min(MONITOR_MAX_ITEMS, Math.max(1, Math.trunc(Number(request.query?.size ?? MONITOR_MAX_ITEMS)) || 10))
  const workspaceItems = database.workspaces.filter((w) => !w.archived).map(toWorkspaceMonitorItem)
  const quickItems = database.quickSessions.filter((s) => s.status === 'ACTIVE').map(toQuickMonitorItem)
  const all = [...workspaceItems, ...quickItems].sort((a, b) => {
    const diff = PRIORITY_MAP[a.status] - PRIORITY_MAP[b.status]
    return diff !== 0 ? diff : a.key.localeCompare(b.key)
  })
  const start = page * size
  const end = Math.min(start + size, all.length)
  return { items: all.slice(start, end), page, pageSize: size, hasNext: end < all.length, recentItems: pickRecentItems(all, request.query?.recentKeys) }
}

/**
 * 按逗号分隔或数组形式的 recentKeys 从全量 mock 池中筛选最近目标并保持请求顺序。
 *
 * @param all 已过滤归档与排序的候选监控项
 * @param rawKeys 原始 recentKeys 查询值
 * @returns 按请求顺序排列的最近监控项
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function pickRecentItems(all: SessionMonitorItem[], rawKeys: unknown): SessionMonitorItem[] {
  const values = Array.isArray(rawKeys) ? rawKeys : typeof rawKeys === 'string' ? rawKeys.split(',') : []
  const keys = values.map((key) => String(key).trim()).filter(Boolean).slice(0, MONITOR_RECENT_QUERY_LIMIT)
  if (!keys.length) return []
  const byKey = new Map(all.map((item) => [item.key, item]))
  return keys.map((key) => byKey.get(key)).filter((item): item is SessionMonitorItem => Boolean(item))
}

/**
 * 将 mock 工作区记录转换为监控项。
 *
 * @param workspace Mock 工作区记录
 * @returns 监控响应项
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function toWorkspaceMonitorItem(workspace: MockDatabase['workspaces'][number]): SessionMonitorItem {
  return {
    key: `workspace:${workspace.id}`, kind: 'WORKSPACE', projectId: workspace.projectId, workspaceId: workspace.id,
    conversationSessionId: null, title: workspace.name, status: 'RUNNING',
    progressText: STATUS_PROGRESS.RUNNING, pendingCount: 0, taskStartedAt: workspace.updatedAt,
    updatedAt: workspace.updatedAt, lastSequence: 1, stale: false,
  }
}

/**
 * 将 mock 快速会话记录转换为监控项（首条展示待审批便于演示状态层级）。
 *
 * @param session Mock 快速会话记录
 * @returns 监控响应项
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function toQuickMonitorItem(session: MockDatabase['quickSessions'][number]): SessionMonitorItem {
  const waiting = session.titleSource === 'DEFAULT' || session.titleSource === 'AUTO'
  const status: SessionMonitorStatus = waiting ? 'WAITING_APPROVAL' : 'RUNNING'
  return {
    key: `quick:${session.id}`, kind: 'QUICK', projectId: null, workspaceId: null, conversationSessionId: session.id,
    title: session.title, status, progressText: STATUS_PROGRESS[status], pendingCount: waiting ? 1 : 0,
    taskStartedAt: null, updatedAt: session.updatedAt, lastSequence: 1, stale: false,
  }
}

import { ApiError, type ApiRequest } from '@/api/client'
import type { TokenUsagePeriod, TokenUsageProjectRanking, TokenUsageResponse } from '@/modules/audit/api'
import type { MockDatabase, MockRoute } from './core.handlers'

const TOKEN_USAGE_PATH = /^\/audit\/token-usage$/
const AUDIT_LOG_PATH = /^\/audit\/logs$/
const AUDIT_DETAIL_PATH = /^\/audit\/logs\/([^/]+)$/

const AUDIT_LOGS = [
  { id: 'audit-001', createdAt: '2026-12-02T15:42:10.000Z', actorName: '林墨', actorUserId: 'user-lin', action: '创建工作区', targetType: 'WORKSPACE', targetId: '主线开发', result: 'SUCCESS', traceId: 'trace-1', details: '创建 Git 工作区并绑定 develop 分支。' },
  { id: 'audit-002', createdAt: '2026-12-02T15:35:48.000Z', actorName: '陈曦', actorUserId: 'user-chen', action: '引用 Skill', targetType: 'PROJECT', targetId: 'Spring 服务开发', result: 'SUCCESS', traceId: 'trace-2', details: '将平台公共 Skill 引用到项目。' },
  { id: 'audit-003', createdAt: '2026-12-02T15:18:21.000Z', actorName: '唐宁', actorUserId: 'user-tang', action: '授权 MCP', targetType: 'PROJECT', targetId: 'CI 检查服务', result: 'FAILED', traceId: 'trace-3', details: '项目权限不足，授权请求被拒绝。' },
]

const PROJECT_USAGE: TokenUsageProjectRanking[] = [
  { rank: 1, projectId: 'project-nexum', projectName: 'Nexum Craft 平台', promptTokens: 1200, completionTokens: 300, contextTokens: 1800, totalTokens: 1500, modelCalls: 2, eventCount: 1 },
  { rank: 2, projectId: 'project-payment', projectName: '支付流程探索', promptTokens: 860, completionTokens: 240, contextTokens: 1100, totalTokens: 1100, modelCalls: 2, eventCount: 1 },
  { rank: 3, projectId: 'project-template', projectName: '研发模板实验室', promptTokens: 420, completionTokens: 80, contextTokens: 540, totalTokens: 500, modelCalls: 1, eventCount: 1 },
]

function startOfPeriod(period: TokenUsagePeriod, date: string) {
  const anchor = new Date(`${date}T00:00:00+08:00`)
  if (period === 'MONTH') anchor.setUTCDate(1)
  if (period === 'YEAR') {
    anchor.setUTCDate(1)
    anchor.setUTCMonth(0)
  }
  return anchor
}

function endOfPeriod(period: TokenUsagePeriod, start: Date) {
  const end = new Date(start)
  if (period === 'DAY') end.setUTCDate(end.getUTCDate() + 1)
  if (period === 'MONTH') end.setUTCMonth(end.getUTCMonth() + 1)
  if (period === 'YEAR') end.setUTCFullYear(end.getUTCFullYear() + 1)
  return end
}

function summarize(items: TokenUsageProjectRanking[]) {
  return items.reduce((summary, item) => ({
    promptTokens: summary.promptTokens + item.promptTokens,
    completionTokens: summary.completionTokens + item.completionTokens,
    contextTokens: summary.contextTokens + item.contextTokens,
    totalTokens: summary.totalTokens + item.totalTokens,
    modelCalls: summary.modelCalls + item.modelCalls,
    eventCount: summary.eventCount + item.eventCount,
  }), { promptTokens: 0, completionTokens: 0, contextTokens: 0, totalTokens: 0, modelCalls: 0, eventCount: 0 })
}

function handleTokenUsage(request: ApiRequest, _database: MockDatabase): TokenUsageResponse {
  const period = (String(request.query?.period || 'DAY').toUpperCase()) as TokenUsagePeriod
  const date = String(request.query?.date || '2026-12-06')
  const projectId = typeof request.query?.projectId === 'string' ? request.query.projectId : ''
  const filtered = projectId ? PROJECT_USAGE.filter((item) => item.projectId === projectId) : PROJECT_USAGE
  const page = Math.max(1, Number(request.query?.page || 1))
  const pageSize = Math.max(1, Number(request.query?.pageSize || 5))
  const start = startOfPeriod(period, date)
  const end = endOfPeriod(period, start)
  const items = filtered.slice((page - 1) * pageSize, page * pageSize).map((item, index) => ({
    ...item,
    rank: (page - 1) * pageSize + index + 1,
  }))
  return {
    period,
    timezone: 'Asia/Shanghai',
    from: start.toISOString(),
    to: end.toISOString(),
    currentUser: summarize(filtered),
    projects: { items, page, pageSize, total: filtered.length, totalPages: filtered.length ? Math.ceil(filtered.length / pageSize) : 0 },
  }
}

function auditId(request: ApiRequest) {
  return request.path.match(AUDIT_DETAIL_PATH)?.[1] ?? ''
}

function handleAuditLogs(request: ApiRequest, _database: MockDatabase) {
  const keyword = String(request.query?.keyword || '').trim().toLowerCase()
  const result = String(request.query?.result || '').toUpperCase()
  const filtered = AUDIT_LOGS.filter((item) => {
    const matchesKeyword = !keyword || [item.actorName, item.action, item.targetId, item.targetType].some((value) => value.toLowerCase().includes(keyword))
    return matchesKeyword && (!result || item.result === result)
  })
  const page = Math.max(1, Number(request.query?.page || 1))
  const pageSize = Math.max(1, Number(request.query?.pageSize || 5))
  const start = (page - 1) * pageSize
  return { items: filtered.slice(start, start + pageSize), page, pageSize, total: filtered.length, totalPages: filtered.length ? Math.ceil(filtered.length / pageSize) : 0 }
}

function handleAuditDetail(request: ApiRequest) {
  const item = AUDIT_LOGS.find((entry) => entry.id === auditId(request))
  if (!item) throw new ApiError(404, 'NOT_FOUND', '审计记录不存在')
  return item
}

export function createAuditHandlers(): MockRoute[] {
  return [
    { method: 'GET', pattern: TOKEN_USAGE_PATH, handler: handleTokenUsage },
    { method: 'GET', pattern: AUDIT_LOG_PATH, handler: handleAuditLogs },
    { method: 'GET', pattern: AUDIT_DETAIL_PATH, handler: handleAuditDetail },
  ]
}

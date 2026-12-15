import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'

export type AuditResult = 'success' | 'failed'

export interface AuditRecord {
  id: string
  time: string
  actor: string
  action: string
  target: string
  scope: string
  result: AuditResult
  details: string
  ip: string
}

interface BackendAuditLog {
  id: string
  createdAt: string
  actorName: string
  actorUserId: string | null
  action: string
  targetType: string | null
  targetId: string | null
  result: string
  traceId: string | null
  details: string | null
}

export interface AuditLogQuery {
  keyword?: string
  result?: AuditResult
  page: number
  pageSize?: number
}

function normalizeAudit(item: BackendAuditLog): AuditRecord {
  return {
    id: String(item.id),
    time: item.createdAt.replace('T', ' ').replace(/\.\d{3}Z$/, ''),
    actor: item.actorName || '未知操作者',
    action: item.action,
    target: item.targetId || item.targetType || '未知对象',
    scope: item.targetType || '平台',
    result: item.result.toUpperCase() === 'SUCCESS' ? 'success' : 'failed',
    details: item.details || '无详情',
    ip: item.traceId || '无 traceId',
  }
}

/**
 * 查询平台审计记录分页。
 * @param query 审计筛选和分页条件
 * @returns 审计记录分页
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function getAuditLogs(query: AuditLogQuery): Promise<PageResult<AuditRecord>> {
  return apiClient.get<PageResult<BackendAuditLog>>('/audit/logs', {
    query: { keyword: query.keyword, result: query.result ? query.result.toUpperCase() : undefined, page: query.page, pageSize: query.pageSize },
  }).then((response) => ({ ...response, items: response.items.map(normalizeAudit) }))
}

/**
 * 查询单条平台审计详情。
 * @param id 审计记录标识
 * @returns 审计详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function getAuditDetail(id: string): Promise<AuditRecord> {
  return apiClient.get<BackendAuditLog>(`/audit/logs/${encodeURIComponent(id)}`).then(normalizeAudit)
}

export type TokenUsagePeriod = 'DAY' | 'MONTH' | 'YEAR'

export interface TokenUsageQuery {
  period: TokenUsagePeriod
  date?: string
  projectId?: string
  userId?: string
  workspaceId?: string
  page: number
  pageSize?: number
}

export interface TokenUsageSummary {
  promptTokens: number
  completionTokens: number
  contextTokens: number
  totalTokens: number
  modelCalls: number
  eventCount: number
}

export interface TokenUsageProjectRanking extends TokenUsageSummary {
  rank: number
  projectId: string
  projectName: string
}

export interface TokenUsageResponse {
  period: TokenUsagePeriod
  timezone: string
  from: string
  to: string
  currentUser: TokenUsageSummary
  projects: PageResult<TokenUsageProjectRanking>
}

interface BackendTokenUsageResponse extends Omit<TokenUsageResponse, 'projects'> {
  projects: PageResult<Omit<TokenUsageProjectRanking, 'projectId'> & { projectId: string }>
}

function normalizeSummary(summary: TokenUsageSummary): TokenUsageSummary {
  return {
    promptTokens: Number(summary.promptTokens || 0),
    completionTokens: Number(summary.completionTokens || 0),
    contextTokens: Number(summary.contextTokens || 0),
    totalTokens: Number(summary.totalTokens || 0),
    modelCalls: Number(summary.modelCalls || 0),
    eventCount: Number(summary.eventCount || 0),
  }
}

function normalizeResponse(response: BackendTokenUsageResponse): TokenUsageResponse {
  return {
    ...response,
    currentUser: normalizeSummary(response.currentUser),
    projects: {
      ...response.projects,
      items: response.projects.items.map((item) => ({
        ...item,
        ...normalizeSummary(item),
        projectId: String(item.projectId),
      })),
    },
  }
}

/** 查询当前用户的 Token 汇总与项目排行榜。 */
export function getTokenUsage(query: TokenUsageQuery): Promise<TokenUsageResponse> {
  return apiClient.get<BackendTokenUsageResponse>('/audit/token-usage', {
    query: {
      period: query.period,
      date: query.date,
      projectId: query.projectId,
      userId: query.userId,
      workspaceId: query.workspaceId,
      page: query.page,
      pageSize: query.pageSize,
    },
  }).then(normalizeResponse)
}

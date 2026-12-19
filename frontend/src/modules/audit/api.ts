import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import { translate } from '@/i18n'

export type AuditResult = 'success' | 'failed'
export type AuditType = 'LOGIN' | 'OPERATION'

export interface AuditRecord {
  id: string
  auditType: AuditType
  time: string
  actor: string
  actorAccount: string
  actionCode: string
  action: string
  targetType: string
  targetId: string
  target: string
  scope: string
  result: AuditResult
  details: string
  ip: string
  userAgent: string
  traceId: string
}

interface BackendAuditLog {
  id: string
  createdAt: string
  auditType: string | null
  actorName: string | null
  actorAccount: string | null
  actorUserId: string | null
  action: string | null
  actionLabel: string | null
  targetType: string | null
  targetTypeLabel: string | null
  targetId: string | null
  targetName: string | null
  result: string | null
  clientIp: string | null
  userAgent: string | null
  traceId: string | null
  details: string | null
}

export interface AuditLogQuery {
  keyword?: string
  result?: AuditResult
  auditType?: AuditType
  page: number
  pageSize?: number
}

const TARGET_TYPE_LABELS: Record<string, string> = {
  get AUTH_SESSION() { return translate('au.targetAuthSession') },
  get DEPARTMENT() { return translate('au.targetDepartment') },
  get MCP() { return translate('au.targetMcp') },
  get PLATFORM() { return translate('au.targetPlatform') },
  get PROJECT() { return translate('au.targetProject') },
  get ROLE() { return translate('au.targetRole') },
  get SKILL() { return translate('nav.marketplace.skill') },
  get USER() { return translate('au.targetUser') },
  get WORKSPACE() { return translate('au.targetWorkspace') },
}

/**
 * 将后端对象类型编码转换为用户可读的中文名称。
 *
 * @param item 后端审计记录
 * @returns 对象类型中文名称
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
function resolveTargetTypeLabel(item: BackendAuditLog): string {
  return item.targetTypeLabel || TARGET_TYPE_LABELS[item.targetType || ''] || translate('au.targetFallback')
}

/**
 * 将后端时间戳格式化为本地年月日时分秒。
 *
 * @param value 后端原始时间字符串
 * @returns YYYY-MM-DD HH:mm:ss 格式时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function formatAuditTimestamp(value: string): string {
  if (!value) return '-'
  const parsed = new Date(value)
  if (/[zZ]|[+-]\d{2}:?\d{2}$/.test(value) && !Number.isNaN(parsed.getTime())) {
    const pad = (num: number) => String(num).padStart(2, '0')
    return `${parsed.getFullYear()}-${pad(parsed.getMonth() + 1)}-${pad(parsed.getDate())} ${pad(parsed.getHours())}:${pad(parsed.getMinutes())}:${pad(parsed.getSeconds())}`
  }
  return value.replace('T', ' ').replace(/\.\d+/, '').slice(0, 19)
}

/**
 * 将后端审计记录转换为页面展示模型。
 *
 * @param item 后端审计记录
 * @returns 页面审计记录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
function normalizeAudit(item: BackendAuditLog): AuditRecord {
  const auditType: AuditType = item.auditType === 'LOGIN' ? 'LOGIN' : 'OPERATION'
  const actionCode = item.action || 'UNKNOWN'
  const targetType = item.targetType || 'PLATFORM'
  const targetTypeLabel = resolveTargetTypeLabel(item)
  return {
    id: String(item.id),
    auditType,
    time: formatAuditTimestamp(item.createdAt),
    actor: item.actorName || translate('au.unknownActor'),
    actorAccount: item.actorAccount || translate('au.unknownAccount'),
    actionCode,
    action: item.actionLabel || item.action || translate('au.otherAction'),
    targetType,
    targetId: item.targetId || '',
    target: item.targetName || item.targetId || targetTypeLabel,
    scope: targetTypeLabel,
    result: item.result?.toUpperCase() === 'SUCCESS' ? 'success' : 'failed',
    details: item.details || translate('au.noDetails'),
    ip: item.clientIp || translate('au.noIp'),
    userAgent: item.userAgent || translate('au.unknownClient'),
    traceId: item.traceId || translate('au.noTraceId'),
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
    query: { keyword: query.keyword, result: query.result ? query.result.toUpperCase() : undefined, type: query.auditType, page: query.page, pageSize: query.pageSize },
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

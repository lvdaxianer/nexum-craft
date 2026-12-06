import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'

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

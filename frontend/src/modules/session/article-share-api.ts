import { apiClient } from '@/api'

export type ArticleShareScope =
  | { type: 'quick'; id: string }
  | { type: 'workspace'; id: string }

export type ArticleShareStatus = 'ACTIVE' | 'REVOKED' | 'EXPIRED' | string

export interface ArticleShareRecord {
  id: string
  title: string
  sourcePath: string
  publicUrl: string
  expiresAt: string
  status: ArticleShareStatus
  createdAt: string
  revokedAt: string | null
}

export interface ArticleSharePage {
  items: ArticleShareRecord[]
  page: number
  pageSize: number
  total: number
  totalPages: number
  hasNext: boolean
}

interface BackendArticleSharePage {
  items: ArticleShareRecord[]
  page: number
  pageSize: number
  total: number
  totalPages: number
  hasNext: boolean
}

function articleSharesPath(scope: ArticleShareScope, shareId = ''): string {
  const collection = scope.type === 'quick' ? 'sessions' : 'workspaces'
  const suffix = shareId ? `/${encodeURIComponent(shareId)}` : ''
  return `/${collection}/${encodeURIComponent(scope.id)}/article-shares${suffix}`
}

function normalizeRecord(record: ArticleShareRecord): ArticleShareRecord {
  return {
    ...record,
    id: String(record.id),
    sourcePath: String(record.sourcePath),
    publicUrl: String(record.publicUrl),
    revokedAt: record.revokedAt ?? null,
  }
}

function normalizePage(page: BackendArticleSharePage): ArticleSharePage {
  return {
    items: (page.items ?? []).map(normalizeRecord),
    page: Number(page.page) || 1,
    pageSize: Number(page.pageSize) || 20,
    total: Number(page.total) || 0,
    totalPages: Number(page.totalPages) || 0,
    hasNext: Boolean(page.hasNext),
  }
}

/**
 * 按当前会话作用域分页查询文章共享地址；页面未打开共享抽屉时不会调用。
 * @param scope quick session 或工作区会话作用域
 * @param query 分页参数
 * @return 共享地址分页
 */
export function listArticleSharesRequest(
  scope: ArticleShareScope,
  query: { page?: number; pageSize?: number } = {},
): Promise<ArticleSharePage> {
  return apiClient.get<BackendArticleSharePage>(articleSharesPath(scope), {
    query: {
      page: Math.max(1, query.page ?? 1),
      pageSize: Math.min(100, Math.max(1, query.pageSize ?? 20)),
    },
    skipGlobalLoading: true,
  }).then(normalizePage)
}

/** 撤销当前会话作用域中的共享地址。 */
export function revokeArticleShareRequest(scope: ArticleShareScope, shareId: string): Promise<ArticleShareRecord> {
  return apiClient.delete<ArticleShareRecord>(articleSharesPath(scope, shareId)).then(normalizeRecord)
}

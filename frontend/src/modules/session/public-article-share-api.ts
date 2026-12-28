import { apiClient } from '@/api'

export interface PublicArticleShare {
  title: string
  content: string
  expiresAt: string
}

/** 通过公开 bearer token 读取不可变的文章快照，不携带登录凭证。 */
export function getPublicArticleShareRequest(token: string): Promise<PublicArticleShare> {
  return apiClient.get<PublicArticleShare>(`/public/article-shares/${encodeURIComponent(token)}`, {
    skipAuth: true,
    skipRefresh: true,
    skipGlobalLoading: true,
  }).then((result) => ({
    title: String(result.title),
    content: String(result.content),
    expiresAt: String(result.expiresAt),
  }))
}

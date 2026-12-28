import { apiClient } from '@/api'

export interface PublicArticleShare {
  title: string
  content: string | null
  expiresAt: string
  fileName: string
  contentType: string
  previewKind: 'MARKDOWN' | 'TEXT' | 'PDF' | 'DOCX' | 'XLSX' | 'IMAGE' | 'BINARY'
  fileSize: number
  downloadUrl: string | null
}

/** 通过公开 bearer token 读取不可变的文章快照，不携带登录凭证。 */
export function getPublicArticleShareRequest(token: string): Promise<PublicArticleShare> {
  return apiClient.get<PublicArticleShare>(`/public/article-shares/${encodeURIComponent(token)}`, {
    skipAuth: true,
    skipRefresh: true,
    skipGlobalLoading: true,
  }).then((result) => ({
    title: String(result.title),
    content: typeof result.content === 'string' ? result.content : null,
    expiresAt: String(result.expiresAt),
    fileName: String(result.fileName || 'download'),
    contentType: String(result.contentType || 'application/octet-stream'),
    previewKind: normalizePreviewKind(result.previewKind),
    fileSize: Number(result.fileSize || 0),
    downloadUrl: typeof result.downloadUrl === 'string' ? result.downloadUrl : null,
  }))
}

/**
 * 下载公开分享快照的原始文件，不携带登录凭证。
 *
 * @param downloadUrl 服务端返回的匿名下载地址
 * @returns 文件二进制 Blob
 */
export async function downloadPublicArticleShareRequest(downloadUrl: string): Promise<Blob> {
  const response = await fetch(downloadUrl, { credentials: 'omit' })
  if (!response.ok) throw new Error('文件下载失败')
  return response.blob()
}

function normalizePreviewKind(value: unknown): PublicArticleShare['previewKind'] {
  return ['MARKDOWN', 'TEXT', 'PDF', 'DOCX', 'XLSX', 'IMAGE', 'BINARY'].includes(String(value))
    ? value as PublicArticleShare['previewKind']
    : 'BINARY'
}

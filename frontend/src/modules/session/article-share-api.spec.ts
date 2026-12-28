import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { listArticleSharesRequest, revokeArticleShareRequest } from './article-share-api'

describe('article share API', () => {
  beforeEach(() => vi.restoreAllMocks())

  it('maps quick and workspace scopes to their protected endpoints', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({
      items: [{ id: 42, title: '文章', sourcePath: 'docs/a.md', publicUrl: '/share/a', expiresAt: 'later', status: 'ACTIVE', createdAt: 'now' }],
      page: 1,
      pageSize: 20,
      total: 1,
      totalPages: 1,
      hasNext: false,
    })

    await expect(listArticleSharesRequest({ type: 'quick', id: 'quick/1' })).resolves.toMatchObject({ items: [{ id: '42' }] })
    expect(get).toHaveBeenCalledWith('/sessions/quick%2F1/article-shares', expect.objectContaining({
      query: { page: 1, pageSize: 20 },
      skipGlobalLoading: true,
    }))

    await listArticleSharesRequest({ type: 'workspace', id: 'workspace-1' }, { page: 2, pageSize: 40 })
    expect(get).toHaveBeenLastCalledWith('/workspaces/workspace-1/article-shares', expect.objectContaining({
      query: { page: 2, pageSize: 40 },
    }))
  })

  it('uses the scope-specific revoke endpoint and normalizes nullable fields', async () => {
    const remove = vi.spyOn(apiClient, 'delete').mockResolvedValue({
      id: 'share-1', title: '文章', sourcePath: 'docs/a.md', publicUrl: '/share/a',
      expiresAt: 'later', status: 'REVOKED', createdAt: 'now', revokedAt: undefined,
    })

    await expect(revokeArticleShareRequest({ type: 'workspace', id: 'workspace-1' }, 'share/1')).resolves.toMatchObject({
      id: 'share-1', revokedAt: null,
    })
    expect(remove).toHaveBeenCalledWith('/workspaces/workspace-1/article-shares/share%2F1')
  })
})

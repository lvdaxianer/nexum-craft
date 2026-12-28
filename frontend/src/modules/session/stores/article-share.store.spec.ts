import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as shareApi from '../article-share-api'
import { useArticleShareStore } from './article-share.store'

const page = (id: string, title = '文章'): shareApi.ArticleSharePage => ({
  items: [{ id, title, sourcePath: 'docs/a.md', publicUrl: `/share/${id}`, expiresAt: 'later', status: 'ACTIVE', createdAt: 'now', revokedAt: null }],
  page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false,
})

describe('article share store', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
  })

  it('keeps only the active scope result when sessions switch during a request', async () => {
    let resolveQuick!: (value: shareApi.ArticleSharePage) => void
    const quickRequest = new Promise<shareApi.ArticleSharePage>((resolve) => { resolveQuick = resolve })
    vi.spyOn(shareApi, 'listArticleSharesRequest')
      .mockReturnValueOnce(quickRequest)
      .mockResolvedValueOnce(page('workspace-share', '工作区文章'))
    const store = useArticleShareStore()

    const oldOpen = store.open({ type: 'quick', id: 'quick-1' })
    await expect(store.open({ type: 'workspace', id: 'workspace-1' })).resolves.toBe(true)
    resolveQuick(page('quick-share'))
    await oldOpen

    expect(store.activeScope).toEqual({ type: 'workspace', id: 'workspace-1' })
    expect(store.items.map((item) => item.id)).toEqual(['workspace-share'])
  })

  it('clears stale rows on every open and allows a failed request to retry', async () => {
    const request = vi.spyOn(shareApi, 'listArticleSharesRequest')
      .mockRejectedValueOnce(new Error('共享服务暂不可用'))
      .mockResolvedValueOnce(page('share-2'))
    const store = useArticleShareStore()
    const scope = { type: 'quick' as const, id: 'quick-1' }

    await expect(store.open(scope)).resolves.toBe(false)
    expect(store.error).toBe('共享服务暂不可用')
    await expect(store.open(scope)).resolves.toBe(true)

    expect(request).toHaveBeenCalledTimes(2)
    expect(store.items.map((item) => item.id)).toEqual(['share-2'])
    expect(store.error).toBe('')
  })

  it('updates the matching row after revoke and restores pending state on failure', async () => {
    vi.spyOn(shareApi, 'listArticleSharesRequest').mockResolvedValue(page('share-1'))
    const revoke = vi.spyOn(shareApi, 'revokeArticleShareRequest').mockResolvedValue({ ...page('share-1').items[0], status: 'REVOKED' })
    const store = useArticleShareStore()
    const scope = { type: 'workspace' as const, id: 'workspace-1' }
    await store.open(scope)
    await expect(store.revoke(scope, 'share-1')).resolves.toMatchObject({ status: 'REVOKED' })

    expect(revoke).toHaveBeenCalledWith(scope, 'share-1')
    expect(store.items[0].status).toBe('REVOKED')
    expect(store.pendingRevokeId).toBeNull()
  })
})

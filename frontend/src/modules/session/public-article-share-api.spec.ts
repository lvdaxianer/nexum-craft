import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { downloadPublicArticleShareRequest, getPublicArticleShareRequest } from './public-article-share-api'

describe('public article share API', () => {
  beforeEach(() => vi.restoreAllMocks())
  afterEach(() => vi.unstubAllGlobals())

  it('reads a token-encoded public snapshot without auth or global loading', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({
      title: '文章', content: '# 正文', expiresAt: 'later', fileName: 'article.md',
      contentType: 'text/markdown', previewKind: 'MARKDOWN', fileSize: 7,
      downloadUrl: 'https://example.com/download',
    })

    await expect(getPublicArticleShareRequest('token/a+b')).resolves.toEqual({
      title: '文章', content: '# 正文', expiresAt: 'later', fileName: 'article.md',
      contentType: 'text/markdown', previewKind: 'MARKDOWN', fileSize: 7,
      downloadUrl: 'https://example.com/download',
    })
    expect(get).toHaveBeenCalledWith('/public/article-shares/token%2Fa%2Bb', {
      skipAuth: true, skipRefresh: true, skipGlobalLoading: true,
    })
  })

  it('downloads public bytes without attaching a logged-in credential', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(new Uint8Array([1, 2])))
    vi.stubGlobal('fetch', fetchMock)

    await downloadPublicArticleShareRequest('https://example.com/download/token')

    expect(fetchMock).toHaveBeenCalledWith('https://example.com/download/token', { credentials: 'omit' })
  })
})

import { beforeEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { getPublicArticleShareRequest } from './public-article-share-api'

describe('public article share API', () => {
  beforeEach(() => vi.restoreAllMocks())

  it('reads a token-encoded public snapshot without auth or global loading', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({ title: '文章', content: '# 正文', expiresAt: 'later' })

    await expect(getPublicArticleShareRequest('token/a+b')).resolves.toEqual({
      title: '文章', content: '# 正文', expiresAt: 'later',
    })
    expect(get).toHaveBeenCalledWith('/public/article-shares/token%2Fa%2Bb', {
      skipAuth: true, skipRefresh: true, skipGlobalLoading: true,
    })
  })
})

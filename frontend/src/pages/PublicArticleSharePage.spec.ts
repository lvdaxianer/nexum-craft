import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as shareApi from '@/modules/session/public-article-share-api'
import PublicArticleSharePage from './PublicArticleSharePage.vue'

describe('PublicArticleSharePage', () => {
  beforeEach(() => vi.restoreAllMocks())

  async function mountPage(token = 'token-1') {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/share/articles/:token', component: PublicArticleSharePage }],
    })
    await router.push(`/share/articles/${encodeURIComponent(token)}`)
    await router.isReady()
    return { router, wrapper: mount(PublicArticleSharePage, { global: { plugins: [router] } }) }
  }

  it('loads an anonymous snapshot and safely renders Markdown structures', async () => {
    vi.spyOn(shareApi, 'getPublicArticleShareRequest').mockResolvedValue({
      title: '公开技术方案',
      content: '# 标题\n\n正文 [安全链接](https://example.com)\n\n[危险链接](javascript:alert(1))\n\n<script>alert(1)</script>\n\n```ts\nconst value = 1\n```\n\n| 字段 | 值 |\n| --- | --- |\n| A | B |',
      expiresAt: '2027-01-01T00:00:00Z',
    })
    const { wrapper } = await mountPage()
    await flushPromises()

    expect(wrapper.get('[data-testid="public-article"]').text()).toContain('公开技术方案')
    const content = wrapper.get('[data-testid="public-article-content"]')
    expect(content.find('h1').text()).toBe('标题')
    expect(content.find('pre code').text()).toContain('const value = 1')
    expect(content.find('table').exists()).toBe(true)
    expect(content.findAll('a')).toHaveLength(1)
    expect(content.html()).toContain('&lt;script&gt;alert(1)&lt;/script&gt;')
    expect(content.html()).not.toContain('javascript:')
    expect(content.html()).not.toContain('onerror')
  })

  it('shows invalid/expired/revoked link errors and supports retry', async () => {
    const load = vi.spyOn(shareApi, 'getPublicArticleShareRequest')
      .mockRejectedValueOnce(new Error('共享地址已失效'))
      .mockResolvedValue({ title: '重试成功', content: '正文', expiresAt: 'later' })
    const { wrapper } = await mountPage('revoked-token')
    await flushPromises()

    expect(wrapper.get('[data-testid="public-share-error"]').text()).toContain('共享地址已失效')
    await wrapper.get('[data-testid="public-share-retry"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="public-article"]').text()).toContain('重试成功')
    expect(load).toHaveBeenCalledTimes(2)
  })
})

import { createPinia, setActivePinia } from 'pinia'
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessageBox } from 'element-plus'
import * as shareApi from '../article-share-api'
import SessionShareLinksDrawer from './SessionShareLinksDrawer.vue'

const share = (id = 'share-1', status: shareApi.ArticleShareStatus = 'ACTIVE'): shareApi.ArticleShareRecord => ({
  id, title: '技术方案', sourcePath: 'references/design/article.md', publicUrl: `https://example.test/share/${id}`,
  expiresAt: '2027-01-01T00:00:00Z', status, createdAt: '2026-12-28T00:00:00Z', revokedAt: status === 'REVOKED' ? '2026-12-29T00:00:00Z' : null,
})

const page = (items: shareApi.ArticleShareRecord[] = [share()]): shareApi.ArticleSharePage => ({
  items, page: 1, pageSize: 20, total: items.length, totalPages: 1, hasNext: false,
})

describe('SessionShareLinksDrawer', () => {
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.restoreAllMocks()
    Object.defineProperty(navigator, 'clipboard', {
      configurable: true,
      value: { writeText: vi.fn().mockResolvedValue(undefined) },
    })
  })

  it('loads once after mounting, renders the current scope and copies a link', async () => {
    const list = vi.spyOn(shareApi, 'listArticleSharesRequest').mockResolvedValue(page())
    const wrapper = mount(SessionShareLinksDrawer, {
      props: { scope: { type: 'quick', id: 'quick-1' } },
      global: { plugins: [createPinia()] },
    })
    expect(list).toHaveBeenCalledTimes(1)
    expect(list).toHaveBeenCalledWith({ type: 'quick', id: 'quick-1' }, { page: 1, pageSize: 20 })
    await flushPromises()

    expect(wrapper.text()).toContain('技术方案')
    await wrapper.get('[data-testid="share-copy-share-1"]').trigger('click')
    expect(navigator.clipboard.writeText).toHaveBeenCalledWith('https://example.test/share/share-1')
  })

  it('shows a retryable error and loads the result after retry', async () => {
    const list = vi.spyOn(shareApi, 'listArticleSharesRequest').mockRejectedValue(new Error('列表暂不可用'))
    const wrapper = mount(SessionShareLinksDrawer, {
      props: { scope: { type: 'workspace', id: 'workspace-1' } },
      global: { plugins: [createPinia()] },
    })
    await flushPromises()
    expect(wrapper.get('[data-testid="share-error"]').text()).toContain('列表暂不可用')
    list.mockResolvedValueOnce(page([share('share-retried')]))
    await wrapper.get('[data-testid="share-retry"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="share-row-share-retried"]').exists()).toBe(true)
  })

  it('asks for confirmation before revoking and keeps revoked rows visible', async () => {
    vi.spyOn(shareApi, 'listArticleSharesRequest').mockResolvedValue(page())
    vi.spyOn(shareApi, 'revokeArticleShareRequest').mockResolvedValue({ ...share(), status: 'REVOKED', revokedAt: 'now' })
    const wrapper = mount(SessionShareLinksDrawer, {
      props: { scope: { type: 'workspace', id: 'workspace-1' } },
      global: { plugins: [createPinia()] },
    })
    await flushPromises()
    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    await wrapper.get('[data-testid="share-revoke-share-1"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalled()
    expect(wrapper.get('[data-testid="share-row-share-1"]').text()).toContain('已撤销')
    expect(wrapper.get('.share-list__status').classes()).toContain('is-revoked')
    expect(wrapper.get('[data-testid="share-copy-share-1"]').attributes('disabled')).toBeDefined()
  })

  it('keeps the copy action recoverable when the browser clipboard rejects', async () => {
    vi.spyOn(shareApi, 'listArticleSharesRequest').mockResolvedValue(page())
    const writeText = vi.fn().mockRejectedValue(new Error('clipboard denied'))
    Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText } })
    const wrapper = mount(SessionShareLinksDrawer, {
      props: { scope: { type: 'quick', id: 'quick-1' } },
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    await wrapper.get('[data-testid="share-copy-share-1"]').trigger('click')
    await flushPromises()

    expect(wrapper.get('[role="alert"]').text()).toContain('clipboard denied')
    expect(wrapper.get('[data-testid="share-copy-share-1"]').attributes('disabled')).toBeUndefined()
  })

  it('keeps existing rows mounted while a refresh is pending and exposes preview access', async () => {
    let resolveRefresh!: (value: shareApi.ArticleSharePage) => void
    const firstPage = { ...page(), total: 2, totalPages: 2, hasNext: true }
    const list = vi.spyOn(shareApi, 'listArticleSharesRequest')
      .mockResolvedValueOnce(firstPage)
      .mockReturnValueOnce(new Promise<shareApi.ArticleSharePage>((resolve) => { resolveRefresh = resolve }))
    const wrapper = mount(SessionShareLinksDrawer, {
      props: { scope: { type: 'quick', id: 'quick-1' } },
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    expect(wrapper.get('[data-testid="share-preview-share-1"]').attributes()).toMatchObject({
      href: 'https://example.test/share/share-1',
      target: '_blank',
      rel: 'noopener noreferrer',
    })
    const row = wrapper.find('[data-testid="share-row-share-1"]')
    await wrapper.get('.share-pagination button:last-child').trigger('click')
    await wrapper.vm.$nextTick()
    expect(row.exists()).toBe(true)
    resolveRefresh(page())
    await flushPromises()
    expect(list).toHaveBeenCalledTimes(2)
  })
})

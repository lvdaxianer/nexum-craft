import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useSessionStore } from '../stores/session.store'
import SessionListPane from './SessionListPane.vue'

const sessionFixture = {
  id: 'session-1',
  title: '接口梳理',
  titleSource: 'DEFAULT' as const,
  status: 'ACTIVE' as const,
  workspaceId: 'workspace-1',
  forkedFromId: null,
  lastMessageAt: null,
  updatedAt: '2026-12-15T10:00:00Z',
  messageSummary: '',
  tags: [],
}

describe('SessionListPane', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('keeps a recoverable error state and reloads the list after retry', async () => {
    mockApiControl.failNext('/sessions', new ApiError(503, 'SESSION_LIST_UNAVAILABLE', '暂时无法读取会话'))
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    await store.loadSessions()

    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: '', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })
    expect(wrapper.get('[role="alert"]').text()).toContain('暂时无法读取会话')

    await wrapper.get('[role="alert"] button').trigger('click')
    await vi.waitFor(() => expect(wrapper.findAll('.session-row')).toHaveLength(1))

    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.findAll('.session-row')).toHaveLength(1)
  })

  it('offers a clear-filters action when a filter returns no sessions', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [], page: 1, pageSize: 20, total: 0, totalPages: 0, hasNext: false, loading: false, error: '' } })
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: '', archived: false, searchQuery: '不存在', hasFilters: true, createPending: false },
      global: { plugins: [pinia] },
    })

    expect(wrapper.get('[data-testid="clear-filters"]').text()).toContain('清除筛选')
    await wrapper.get('[data-testid="clear-filters"]').trigger('click')
    expect(wrapper.emitted('clear-filters')).toHaveLength(1)
  })

  it('does not show success before the parent confirms a rename was persisted', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    const prompt = vi.spyOn(ElMessageBox, 'prompt').mockResolvedValue({ value: '新标题' } as never)
    const success = vi.spyOn(ElMessage, 'success').mockImplementation(() => ({ close: vi.fn() }) as never)
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: 'session-1', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    await wrapper.get('[aria-label="重命名接口梳理"]').trigger('click')

    expect(prompt).toHaveBeenCalledOnce()
    expect(wrapper.emitted('rename')).toEqual([['session-1', '新标题']])
    expect(success).not.toHaveBeenCalled()
    prompt.mockRestore()
    success.mockRestore()
  })

  it('lets a session attach a tag from the list row', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    await store.loadTags()
    expect(store.tags, store.tagError).toHaveLength(1)
    const attach = vi.spyOn(store, 'attachTag').mockResolvedValue(undefined)
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: 'session-1', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    await wrapper.get('[data-testid="manage-tags-session-1"]').trigger('click')
    await wrapper.get('[data-testid="toggle-tag-session-1-tag-product"]').trigger('click')

    expect(attach).toHaveBeenCalledWith('session-1', 'tag-product')
  })

  it('does not expose metadata mutation controls for archived sessions', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [{ ...sessionFixture, status: 'ARCHIVED' }], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: 'session-1', archived: true, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    expect(wrapper.find('[data-testid="manage-tags-session-1"]').exists()).toBe(false)
    expect(wrapper.find('[aria-label="重命名接口梳理"]').exists()).toBe(false)
    expect(wrapper.find('[aria-label="恢复接口梳理"]').exists()).toBe(true)
  })
})

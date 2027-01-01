import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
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

  afterEach(() => {
    document.querySelectorAll('.el-dropdown__popper').forEach((el) => el.remove())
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

  it('keeps the existing session rows usable when a background refresh times out', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: {
      items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1,
      hasNext: false, loading: false, error: '请求超时，请稍后重试。',
    } })
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: 'session-1', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    expect(wrapper.findAll('.session-row')).toHaveLength(1)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.get('[role="status"]').text()).toContain('请求超时')

    await wrapper.get('[role="status"] button').trigger('click')
    expect(store.loading).toBe(true)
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

    const inlineRenameButton = wrapper.find('[aria-label="重命名接口梳理"]')
    if (inlineRenameButton.exists()) {
      await inlineRenameButton.trigger('click')
    } else {
      await wrapper.get('[data-testid="session-menu-session-1"]').trigger('click')
      await wrapper.vm.$nextTick()
      const renameMenuItem = Array.from(document.body.querySelectorAll<HTMLElement>('.el-dropdown-menu__item')).find((item) => item.textContent?.includes('重命名会话'))
      expect(renameMenuItem).toBeTruthy()
      renameMenuItem?.click()
    }

    await vi.waitFor(() => expect(prompt).toHaveBeenCalledOnce())
    await vi.waitFor(() => expect(wrapper.emitted('rename')).toEqual([['session-1', '新标题']]))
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

    wrapper.get('[data-session-id="session-1"]').findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'tags')
    await wrapper.vm.$nextTick()
    await wrapper.get('[data-testid="toggle-tag-session-1-tag-product"]').trigger('click')

    expect(attach).toHaveBeenCalledWith('session-1', 'tag-product')
  })

  it('exposes the row dropdown trigger for archived sessions without inline mutation buttons', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [{ ...sessionFixture, status: 'ARCHIVED' }], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: 'session-1', archived: true, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    expect(wrapper.find('[data-testid="session-menu-session-1"]').exists()).toBe(true)
    expect(wrapper.find('[aria-label="重命名接口梳理"]').exists()).toBe(false)

    wrapper.get('[data-session-id="session-1"]').findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'restore')
    expect(wrapper.emitted('restore')).toEqual([['session-1']])
  })

  it('opens a labeled dropdown from the row action button and links to the tag picker', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    await store.loadTags()
    const wrapper = mount(SessionListPane, {
      attachTo: document.body,
      props: { activeSessionId: '', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    await wrapper.get('[data-testid="session-menu-session-1"]').trigger('click')
    await wrapper.vm.$nextTick()

    const popperText = document.body.querySelector('.el-dropdown__popper')?.textContent ?? ''
    expect(popperText).toContain('重命名会话')
    expect(popperText).toContain('Fork 会话副本')
    expect(popperText).toContain('管理会话标签')
    expect(popperText).toContain('归档会话')

    wrapper.get('[data-session-id="session-1"]').findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'tags')
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-testid="toggle-tag-session-1-tag-product"]').exists()).toBe(true)
    wrapper.unmount()
  })

  it('closes the tag picker when clicking outside the session row', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    await store.loadTags()
    const wrapper = mount(SessionListPane, {
      attachTo: document.body,
      props: { activeSessionId: 'session-1', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    wrapper.get('[data-session-id="session-1"]').findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'tags')
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-testid="toggle-tag-session-1-tag-product"]').exists()).toBe(true)

    const searchInput = wrapper.get('input[aria-label="搜索会话"]').element
    searchInput.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }))
    searchInput.dispatchEvent(new MouseEvent('mouseup', { bubbles: true }))
    await wrapper.vm.$nextTick()

    expect(wrapper.find('[data-testid="toggle-tag-session-1-tag-product"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('closes the tag picker when pressing Escape', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    await store.loadTags()
    const wrapper = mount(SessionListPane, {
      attachTo: document.body,
      props: { activeSessionId: 'session-1', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    wrapper.get('[data-session-id="session-1"]').findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'tags')
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-testid="toggle-tag-session-1-tag-product"]').exists()).toBe(true)

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }))
    await wrapper.vm.$nextTick()

    expect(wrapper.find('[data-testid="toggle-tag-session-1-tag-product"]').exists()).toBe(false)
    wrapper.unmount()
  })

  it('closes the tag picker after the pointer leaves the session row and its menu', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    await store.loadTags()
    vi.useFakeTimers()
    try {
      const wrapper = mount(SessionListPane, {
        attachTo: document.body,
        props: { activeSessionId: 'session-1', archived: false, searchQuery: '', hasFilters: false, createPending: false },
        global: { plugins: [pinia] },
      })

      wrapper.get('[data-session-id="session-1"]').findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'tags')
      await wrapper.vm.$nextTick()
      const row = wrapper.get('.session-row')
      await row.trigger('mouseenter')
      await row.trigger('mouseleave')

      vi.advanceTimersByTime(120)
      await row.trigger('mouseenter')
      vi.advanceTimersByTime(200)
      await wrapper.vm.$nextTick()
      expect(wrapper.find('[data-testid="toggle-tag-session-1-tag-product"]').exists()).toBe(true)

      await row.trigger('mouseleave')
      vi.advanceTimersByTime(200)
      await wrapper.vm.$nextTick()
      expect(wrapper.find('[data-testid="toggle-tag-session-1-tag-product"]').exists()).toBe(false)
      wrapper.unmount()
    } finally {
      vi.useRealTimers()
    }
  })

  it('offers restore instead of destructive actions in the archived dropdown', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [{ ...sessionFixture, status: 'ARCHIVED' }], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    const wrapper = mount(SessionListPane, {
      attachTo: document.body,
      props: { activeSessionId: '', archived: true, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    await wrapper.get('[data-testid="session-menu-session-1"]').trigger('click')
    await wrapper.vm.$nextTick()

    const popperText = document.body.querySelector('.el-dropdown__popper')?.textContent ?? ''
    expect(popperText).toContain('恢复会话')
    expect(popperText).not.toContain('归档会话')
    wrapper.unmount()
  })

  it('supports current-page batch archive selection in the active list', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [sessionFixture], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: '', archived: false, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    await wrapper.get('[data-testid="toggle-selection-mode"]').trigger('click')
    await wrapper.get('[data-testid="select-session-session-1"]').setValue(true)
    await wrapper.get('[data-testid="batch-archive"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalled()
    expect(wrapper.emitted('batch-archive')).toEqual([[['session-1']]])
    confirm.mockRestore()
  })

  it('keeps explicit confirmation for batch delete in the archived list', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [{ ...sessionFixture, status: 'ARCHIVED' }], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: '', archived: true, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    await wrapper.get('[data-testid="toggle-selection-mode"]').trigger('click')
    await wrapper.get('[data-testid="select-session-session-1"]').setValue(true)
    await wrapper.get('[data-testid="batch-delete"]').trigger('click')
    await flushPromises()

    expect(confirm).toHaveBeenCalled()
    expect(String(confirm.mock.calls[0]?.[0])).toContain('停止运行中的后台任务')
    expect(wrapper.emitted('batch-delete')).toEqual([[['session-1']]])
    confirm.mockRestore()
  })

  it('emits a delete request from the archived dropdown without deleting directly', async () => {
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    store.$patch({ listState: { items: [{ ...sessionFixture, status: 'ARCHIVED' }], page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false, loading: false, error: '' } })
    const wrapper = mount(SessionListPane, {
      props: { activeSessionId: '', archived: true, searchQuery: '', hasFilters: false, createPending: false },
      global: { plugins: [pinia] },
    })

    const confirm = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm' as never)
    wrapper.get('[data-session-id="session-1"]').findComponent({ name: 'ElDropdown' }).vm.$emit('command', 'delete')
    await flushPromises()

    expect(confirm).toHaveBeenCalled()
    expect(String(confirm.mock.calls[0]?.[0])).toContain('停止运行中的后台任务')
    expect(wrapper.emitted('delete')).toEqual([['session-1']])
    confirm.mockRestore()
  })
})

import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { QuickSessionRecord } from '../quick-session-api'
import { resetMockApi, mockApiControl } from '@/api/mock-api'
import SessionModePage from './SessionModePage.vue'
import { useSessionStore } from '../stores/session.store'
import * as notifyModule from '@/utils/notify'

const sessionFixture: QuickSessionRecord = {
  id: 'created-session',
  title: '新会话',
  titleSource: 'DEFAULT',
  status: 'ACTIVE',
  workspaceId: 'created-workspace',
  forkedFromId: null,
  lastMessageAt: null,
  updatedAt: '2026-12-15T10:00:00Z',
  messageSummary: '',
  tags: [],
}

function createTestRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/sessions', name: 'sessions', component: SessionModePage },
      { path: '/sessions/archive', name: 'session-archive', component: SessionModePage },
    ],
  })
}

function mountPage(router = createTestRouter()) {
  return mount(SessionModePage, {
    global: {
      plugins: [createPinia(), router],
      stubs: {
        SessionTagRail: {
          name: 'SessionTagRail',
          props: ['selectedTagId'],
          template: '<aside data-testid="session-tag-rail">标签列</aside>',
        },
        SessionListPane: {
          name: 'SessionListPane',
          props: ['activeSessionId', 'archived', 'createPending'],
          template: '<section data-testid="session-list-pane"><button data-testid="create-session" :disabled="createPending" @click="$emit(\'create\')">创建</button><button data-testid="clear-filters" @click="$emit(\'clear-filters\')">清除筛选</button><button data-testid="request-delete" @click="$emit(\'delete\', \'quick-session-2\')">删除</button></section>',
        },
        SessionChatPane: {
          name: 'SessionChatPane',
          props: ['sessionId', 'readOnly'],
          template: '<main data-testid="session-chat-pane">聊天列</main>',
        },
      },
    },
  })
}

describe('SessionModePage', () => {
  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  it('renders the three columns and restores URL filters and selected session', async () => {
    const router = createTestRouter()
    await router.push('/sessions?tag=tag-product&q=接口&page=2&session=quick-session-1')
    await router.isReady()

    const wrapper = mountPage(router)
    await flushPromises()

    expect(wrapper.find('[data-testid="session-mode-page"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="session-tag-rail"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="session-list-pane"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="session-chat-pane"]').exists()).toBe(true)
    expect(wrapper.findComponent({ name: 'SessionTagRail' }).props('selectedTagId')).toBe('tag-product')
    expect(wrapper.findComponent({ name: 'SessionListPane' }).props('archived')).toBe(false)
    expect(wrapper.findComponent({ name: 'SessionChatPane' }).props('sessionId')).toBe('quick-session-1')
  })

  it('clears URL filters while keeping the selected session context', async () => {
    const router = createTestRouter()
    await router.push('/sessions?tag=tag-product&q=接口&page=2&session=quick-session-1')
    await router.isReady()

    const wrapper = mountPage(router)
    await wrapper.get('[data-testid="clear-filters"]').trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.fullPath).toBe('/sessions?session=quick-session-1')
  })

  it('creates a session and enters it immediately', async () => {
    const router = createTestRouter()
    await router.push('/sessions')
    await router.isReady()
    const pinia = createPinia()
    const sessionStore = useSessionStore(pinia)
    vi.spyOn(sessionStore, 'createSession').mockResolvedValue(sessionFixture)

    const wrapper = mount(SessionModePage, {
      global: {
        plugins: [pinia, router],
        stubs: {
          SessionTagRail: true,
          SessionListPane: { template: '<button data-testid="create-session" @click="$emit(\'create\')">创建</button>' },
          SessionChatPane: true,
        },
      },
    })

    await wrapper.get('[data-testid="create-session"]').trigger('click')
    await flushPromises()

    expect(sessionStore.createSession).toHaveBeenCalledWith({})
    expect(router.currentRoute.value.fullPath).toBe('/sessions?session=created-session')
  })

  it('marks archived sessions read-only and uses archived filter on the archive route', async () => {
    const router = createTestRouter()
    await router.push('/sessions/archive?session=quick-session-2')
    await router.isReady()

    const wrapper = mountPage(router)
    await flushPromises()

    expect(wrapper.findComponent({ name: 'SessionListPane' }).props('archived')).toBe(true)
    expect(wrapper.findComponent({ name: 'SessionChatPane' }).props('readOnly')).toBe(true)
  })

  it('disables repeated create clicks while the request is still pending', async () => {
    const router = createTestRouter()
    await router.push('/sessions')
    await router.isReady()
    const pinia = createPinia()
    const sessionStore = useSessionStore(pinia)
    let resolveCreate!: (value: QuickSessionRecord) => void
    vi.spyOn(sessionStore, 'createSession').mockReturnValue(new Promise((resolve) => { resolveCreate = resolve }))

    const wrapper = mountPageWithPinia(router, pinia)
    const createButton = wrapper.get('[data-testid="create-session"]')
    await createButton.trigger('click')
    await createButton.trigger('click')

    expect(sessionStore.createSession).toHaveBeenCalledTimes(1)
    expect(createButton.attributes('disabled')).toBeDefined()

    resolveCreate(sessionFixture)
    await flushPromises()
    expect(router.currentRoute.value.query.session).toBe('created-session')
  })

  it('switches mobile panes and Escape returns to the session list', async () => {
    const router = createTestRouter()
    await router.push('/sessions')
    await router.isReady()
    const wrapper = mountPage(router)

    expect(wrapper.get('[data-testid="mobile-pane-list"]').classes()).toContain('is-active')
    await wrapper.get('[data-testid="mobile-pane-chat"]').trigger('click')
    expect(wrapper.get('[data-testid="mobile-pane-chat"]').classes()).toContain('is-active')

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await flushPromises()
    expect(wrapper.get('[data-testid="mobile-pane-list"]').classes()).toContain('is-active')
  })

  it('opens the forked session after a successful fork action', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const pinia = createPinia()
    const forked = { ...sessionFixture, id: 'forked-session', forkedFromId: 'quick-session-1' }
    const sessionStore = useSessionStore(pinia)
    vi.spyOn(sessionStore, 'forkSession').mockResolvedValue(forked)
    const wrapper = mountPageWithPinia(router, pinia)

    wrapper.findComponent({ name: 'SessionListPane' }).vm.$emit('fork', 'quick-session-1')
    await flushPromises()

    expect(sessionStore.forkSession).toHaveBeenCalledWith('quick-session-1')
    expect(router.currentRoute.value.query.session).toBe('forked-session')
  })

  it('keeps the current session when Fork fails', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const pinia = createPinia()
    const sessionStore = useSessionStore(pinia)
    vi.spyOn(sessionStore, 'forkSession').mockRejectedValue(new Error('Fork 暂时不可用'))
    const wrapper = mountPageWithPinia(router, pinia)

    wrapper.findComponent({ name: 'SessionListPane' }).vm.$emit('fork', 'quick-session-1')
    await flushPromises()

    expect(sessionStore.forkSession).toHaveBeenCalledWith('quick-session-1')
    expect(router.currentRoute.value.query.session).toBe('quick-session-1')
  })

  it('requires confirmation and keeps the delete dialog open when deletion fails', async () => {
    const router = createTestRouter()
    await router.push('/sessions/archive?session=quick-session-2')
    await router.isReady()
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    const deleteSession = vi.spyOn(store, 'deleteSession').mockRejectedValue(new Error('磁盘清理失败，请重试'))
    const wrapper = mountPageWithPinia(router, pinia)

    await wrapper.get('[data-testid="request-delete"]').trigger('click')
    expect(wrapper.find('[data-testid="delete-session-dialog"]').exists()).toBe(true)
    expect(deleteSession).not.toHaveBeenCalled()

    await wrapper.get('[data-testid="confirm-delete-session"]').trigger('click')
    await flushPromises()

    expect(deleteSession).toHaveBeenCalledWith('quick-session-2')
    expect(wrapper.get('[data-testid="delete-session-error"]').text()).toContain('磁盘清理失败，请重试')
    expect(wrapper.find('[data-testid="delete-session-dialog"]').exists()).toBe(true)
  })

  it('disables repeated permanent-delete confirmation while deletion is pending', async () => {
    const router = createTestRouter()
    await router.push('/sessions/archive?session=quick-session-2')
    await router.isReady()
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    let resolveDelete!: () => void
    const deleteSession = vi.spyOn(store, 'deleteSession').mockReturnValue(new Promise<void>((resolve) => { resolveDelete = resolve }))
    const wrapper = mountPageWithPinia(router, pinia)

    await wrapper.get('[data-testid="request-delete"]').trigger('click')
    const confirmButton = wrapper.get('[data-testid="confirm-delete-session"]')
    await confirmButton.trigger('click')
    await wrapper.vm.$nextTick()
    await confirmButton.trigger('click')

    expect(deleteSession).toHaveBeenCalledOnce()
    expect(confirmButton.attributes('disabled')).toBeDefined()

    resolveDelete()
    await flushPromises()
    expect(wrapper.findComponent({ name: 'ElDrawer' }).props('modelValue')).toBe(false)
  })

  it('shows one success notification only after rename persistence succeeds', async () => {
    const router = createTestRouter()
    await router.push('/sessions')
    await router.isReady()
    const pinia = createPinia()
    const sessionStore = useSessionStore(pinia)
    vi.spyOn(sessionStore, 'renameSession').mockResolvedValue({ ...sessionFixture, title: '新标题', titleSource: 'MANUAL' })
    const success = vi.spyOn(ElMessage, 'success').mockImplementation(() => ({ close: vi.fn() }) as never)
    const wrapper = mount(SessionModePage, {
      global: {
        plugins: [pinia, router],
        stubs: {
          SessionTagRail: true,
          SessionListPane: { template: '<button data-testid="rename-session" @click="$emit(\'rename\', \'session-1\', \'新标题\')">重命名</button>' },
          SessionChatPane: true,
        },
      },
    })

    await wrapper.get('[data-testid="rename-session"]').trigger('click')
    await flushPromises()

    expect(success).toHaveBeenCalledOnce()
    expect(success).toHaveBeenCalledWith('会话名称已更新')
    success.mockRestore()
  })

  it('does not show success when rename persistence fails', async () => {
    const router = createTestRouter()
    await router.push('/sessions')
    await router.isReady()
    const pinia = createPinia()
    const sessionStore = useSessionStore(pinia)
    vi.spyOn(sessionStore, 'renameSession').mockRejectedValue(new Error('重命名失败'))
    const success = vi.spyOn(ElMessage, 'success').mockImplementation(() => ({ close: vi.fn() }) as never)
    const error = vi.spyOn(notifyModule, 'notifyError').mockImplementation(() => ({ close: vi.fn() }) as never)
    const wrapper = mount(SessionModePage, {
      global: {
        plugins: [pinia, router],
        stubs: {
          SessionTagRail: true,
          SessionListPane: { template: '<button data-testid="rename-session" @click="$emit(\'rename\', \'session-1\', \'新标题\')">重命名</button>' },
          SessionChatPane: true,
        },
      },
    })

    await wrapper.get('[data-testid="rename-session"]').trigger('click')
    await flushPromises()

    expect(success).not.toHaveBeenCalled()
    expect(error).toHaveBeenCalledWith('重命名失败')
    success.mockRestore()
    error.mockRestore()
  })
})

function mountPageWithPinia(router: ReturnType<typeof createTestRouter>, pinia: ReturnType<typeof createPinia>) {
  return mount(SessionModePage, {
    global: {
      plugins: [pinia, router],
      stubs: {
        SessionTagRail: { name: 'SessionTagRail', template: '<aside data-testid="session-tag-rail">标签列</aside>' },
        SessionListPane: {
          name: 'SessionListPane',
          props: ['createPending'],
          template: '<section data-testid="session-list-pane"><button data-testid="create-session" :disabled="createPending" @click="$emit(\'create\')">创建</button><button data-testid="request-delete" @click="$emit(\'delete\', \'quick-session-2\')">删除</button></section>',
        },
        SessionChatPane: { name: 'SessionChatPane', template: '<main data-testid="session-chat-pane">聊天列</main>' },
      },
    },
  })
}

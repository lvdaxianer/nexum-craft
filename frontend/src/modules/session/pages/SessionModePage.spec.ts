import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { QuickSessionRecord } from '../quick-session-api'
import * as quickSessionApi from '../quick-session-api'
import * as shareApi from '../article-share-api'
import { resetMockApi, mockApiControl } from '@/api/mock-api'
import SessionModePage from './SessionModePage.vue'
import { useSessionStore } from '../stores/session.store'
import { useMarketplaceStore } from '@/modules/marketplace/stores/marketplace.store'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import * as authApi from '@/modules/auth/api'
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
          template: '<section data-testid="session-list-pane"><button data-testid="create-session" :disabled="createPending" @click="$emit(\'create\')">创建</button><button data-testid="clear-filters" @click="$emit(\'clear-filters\')">清除筛选</button><button data-testid="request-delete" @click="$emit(\'delete\', \'quick-session-2\')">删除</button><button data-testid="request-batch-delete" @click="$emit(\'batch-delete\', [\'quick-session-1\', \'quick-session-2\'])">批量删除</button></section>',
        },
        SessionChatPane: {
          name: 'SessionChatPane',
          props: ['sessionId', 'readOnly', 'composerDisabledHint', 'reloadToken'],
          template: '<main data-testid="session-chat-pane"><header><slot name="actions" /></header><slot name="notice" />聊天列</main>',
        },
      },
    },
  })
}

describe('SessionModePage', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    resetMockApi()
    mockApiControl.setDelay(0)
    vi.spyOn(quickSessionApi, 'syncPersonalSkillsRequest').mockResolvedValue({
      sessionId: 'quick-session-1',
      fingerprint: 'fingerprint-1',
      changed: false,
      skillVersion: 1,
    })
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

  it('opens the quick-session shared links drawer only on demand and closes it when the session changes', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const listShares = vi.spyOn(shareApi, 'listArticleSharesRequest').mockResolvedValue({
      items: [], page: 1, pageSize: 20, total: 0, totalPages: 0, hasNext: false,
    })
    const wrapper = mountPage(router)
    await flushPromises()

    expect(listShares).not.toHaveBeenCalled()
    expect(wrapper.find('.session-mode-page__intro').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('QUICK SESSION MODE')
    expect(wrapper.get('[data-testid="session-chat-pane"] header').find('[data-testid="session-share-entry"]').exists()).toBe(true)
    await wrapper.get('[data-testid="session-share-entry"]').trigger('click')
    await flushPromises()
    expect(listShares).toHaveBeenCalledWith({ type: 'quick', id: 'quick-session-1' }, { page: 1, pageSize: 20 })
    expect(wrapper.find('[data-testid="session-share-drawer"]').exists()).toBe(true)

    await router.push('/sessions?session=quick-session-2')
    await flushPromises()
    expect(wrapper.find('[data-testid="session-share-drawer"]').exists()).toBe(false)
    await wrapper.get('[data-testid="session-share-entry"]').trigger('click')
    await flushPromises()
    expect(listShares).toHaveBeenLastCalledWith({ type: 'quick', id: 'quick-session-2' }, { page: 1, pageSize: 20 })
  })

  it('increments the chat reload token when selecting the active session again', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()

    const wrapper = mountPage(router)
    const list = wrapper.findComponent({ name: 'SessionListPane' })
    const chat = wrapper.findComponent({ name: 'SessionChatPane' })
    expect(chat.props('reloadToken')).toBe(0)

    list.vm.$emit('select', 'quick-session-1')
    await flushPromises()

    expect(chat.props('reloadToken')).toBe(1)
    expect(router.currentRoute.value.query.session).toBe('quick-session-1')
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

  it('does not synchronize personal Skills while switching sessions', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const sync = vi.spyOn(quickSessionApi, 'syncPersonalSkillsRequest')

    const wrapper = mountPage(router)
    await flushPromises()

    expect(sync).not.toHaveBeenCalled()
    expect(wrapper.find('[data-testid="session-chat-pane"]').exists()).toBe(true)
    expect(wrapper.findComponent({ name: 'SessionChatPane' }).props('composerDisabledHint')).toBeUndefined()
  })

  it('shows a version warning and only synchronizes after a manual click', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const pinia = createPinia()
    useMarketplaceStore(pinia).setPersonalSkillVersion(2)
    const me = vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 2,
    })
    const sync = vi.spyOn(quickSessionApi, 'syncPersonalSkillsRequest')
      .mockResolvedValue({ sessionId: 'quick-session-1', fingerprint: 'fingerprint-2', changed: true, skillVersion: 2 })

    const wrapper = mountPageWithPinia(router, pinia)
    await flushPromises()

    await vi.waitFor(() => expect(useSessionStore(pinia).getSessionById('quick-session-1')).toMatchObject({ personalSkillVersion: 1 }))
    expect(wrapper.find('[data-testid="session-skill-sync"]').text()).toContain('版本已变化')
    expect(wrapper.find('[data-testid="session-chat-pane"]').exists()).toBe(true)
    const reload = vi.spyOn(window.location, 'reload').mockImplementation(() => {})
    vi.useFakeTimers()
    await wrapper.get('[data-testid="session-skill-sync"] button').trigger('click')
    await flushPromises()

    expect(sync).toHaveBeenCalledOnce()
    expect(wrapper.find('[data-testid="session-chat-pane"]').exists()).toBe(true)
    const successBanner = wrapper.get('[data-testid="session-skill-sync"]')
    expect(successBanner.text()).toContain('同步成功')
    expect(successBanner.text()).toContain('正在刷新页面')
    expect(successBanner.classes()).toContain('session-skill-sync--success')
    expect(successBanner.get('button').text()).toContain('立即刷新')

    await successBanner.get('button').trigger('click')
    expect(reload).toHaveBeenCalledOnce()
    vi.advanceTimersByTime(1000)
    expect(reload).toHaveBeenCalledTimes(2)
    vi.useRealTimers()

    wrapper.unmount()
    reload.mockRestore()
  })

  it('keeps the chat available when manual Skill synchronization fails and can retry', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const pinia = createPinia()
    useMarketplaceStore(pinia).setPersonalSkillVersion(2)
    vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 2,
    })
    const sync = vi.spyOn(quickSessionApi, 'syncPersonalSkillsRequest')
      .mockRejectedValueOnce(new Error('同步服务暂不可用'))
      .mockResolvedValueOnce({ sessionId: 'quick-session-1', fingerprint: 'fingerprint-2', changed: true, skillVersion: 2 })

    const wrapper = mountPageWithPinia(router, pinia)
    await flushPromises()
    await vi.waitFor(() => expect(wrapper.find('[data-testid="session-skill-sync"]').exists()).toBe(true))
    await wrapper.get('[data-testid="session-skill-sync"] button').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="session-skill-sync"]').text()).toContain('同步服务暂不可用')
    expect(wrapper.get('[data-testid="session-chat-pane"]').find('[data-testid="session-skill-sync"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="session-skill-sync"]').classes()).toContain('session-skill-sync--error')
    await wrapper.get('[data-testid="session-skill-sync"] button').trigger('click')
    await flushPromises()
    expect(sync).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[data-testid="session-chat-pane"]').exists()).toBe(true)
    wrapper.unmount()
  })

  it('queries the current user version and shows manual sync for a never-synced session', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const pinia = createPinia()
    useAuthStore(pinia).currentUser = {
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 0,
    }
    const me = vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      ...useAuthStore(pinia).currentUser!,
      personalSkillVersion: 2,
    })
    vi.spyOn(quickSessionApi, 'listSessionsRequest').mockResolvedValue({
      page: 1, pageSize: 20, total: 1, totalPages: 1, hasNext: false,
      items: [{ ...sessionFixture, id: 'quick-session-1', personalSkillVersion: null }],
    })
    const sync = vi.spyOn(quickSessionApi, 'syncPersonalSkillsRequest')
    const wrapper = mountPageWithPinia(router, pinia)
    await flushPromises()

    await vi.waitFor(() => expect(me).toHaveBeenCalled())
    expect(wrapper.find('[data-testid="session-skill-sync"]').exists()).toBe(true)
    expect(sync).not.toHaveBeenCalled()
  })

  it('queries the current user version again when switching to another quick session', async () => {
    const router = createTestRouter()
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const pinia = createPinia()
    const me = vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 2,
    })
    vi.spyOn(quickSessionApi, 'listSessionsRequest').mockResolvedValue({
      page: 1, pageSize: 20, total: 2, totalPages: 1, hasNext: false,
      items: [
        { ...sessionFixture, id: 'quick-session-1', personalSkillVersion: 2 },
        { ...sessionFixture, id: 'quick-session-2', personalSkillVersion: 2 },
      ],
    })
    const wrapper = mountPageWithPinia(router, pinia)
    await vi.waitFor(() => expect(me).toHaveBeenCalledTimes(1))

    await router.push('/sessions?session=quick-session-2')
    await vi.waitFor(() => expect(me).toHaveBeenCalledTimes(2))

    expect(router.currentRoute.value.query.session).toBe('quick-session-2')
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

  it('notifies the error and keeps the session context when deletion fails', async () => {
    const router = createTestRouter()
    await router.push('/sessions/archive?session=quick-session-2')
    await router.isReady()
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    const deleteSession = vi.spyOn(store, 'deleteSession').mockRejectedValue(new Error('磁盘清理失败，请重试'))
    const error = vi.spyOn(notifyModule, 'notifyError').mockImplementation(() => ({ close: vi.fn() }) as never)
    const wrapper = mountPageWithPinia(router, pinia)

    await wrapper.get('[data-testid="request-delete"]').trigger('click')
    await flushPromises()

    expect(deleteSession).toHaveBeenCalledWith('quick-session-2')
    expect(error).toHaveBeenCalledWith('磁盘清理失败，请重试')
    expect(router.currentRoute.value.query.session).toBe('quick-session-2')
    error.mockRestore()
  })

  it('deletes multiple archived sessions in one batch and clears an active selection', async () => {
    const router = createTestRouter()
    await router.push('/sessions/archive?session=quick-session-2')
    await router.isReady()
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    const deleteSessions = vi.spyOn(store, 'batchDeleteSessions').mockResolvedValue({
      action: 'DELETE', requestedCount: 2, successIds: ['quick-session-1', 'quick-session-2'], failed: [],
    })
    const success = vi.spyOn(ElMessage, 'success').mockImplementation(() => ({ close: vi.fn() }) as never)
    const wrapper = mountPageWithPinia(router, pinia)

    await wrapper.get('[data-testid="request-batch-delete"]').trigger('click')
    await flushPromises()

    expect(deleteSessions).toHaveBeenCalledOnce()
    expect(deleteSessions).toHaveBeenCalledWith(['quick-session-1', 'quick-session-2'])
    expect(success).toHaveBeenCalledWith('已删除 2 个归档会话')
    expect(router.currentRoute.value.query.session).toBeUndefined()
    success.mockRestore()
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
          template: '<section data-testid="session-list-pane"><button data-testid="create-session" :disabled="createPending" @click="$emit(\'create\')">创建</button><button data-testid="request-delete" @click="$emit(\'delete\', \'quick-session-2\')">删除</button><button data-testid="request-batch-delete" @click="$emit(\'batch-delete\', [\'quick-session-1\', \'quick-session-2\'])">批量删除</button></section>',
        },
        SessionChatPane: { name: 'SessionChatPane', template: '<main data-testid="session-chat-pane"><header><slot name="actions" /></header><slot name="notice" />聊天列</main>' },
      },
    },
  })
}

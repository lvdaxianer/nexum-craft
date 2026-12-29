import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessageBox } from 'element-plus'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import * as sessionApi from '../api'
import * as shareApi from '../article-share-api'
import SessionWorkbenchPage from './SessionWorkbenchPage.vue'
import WorkspaceTerminal from '../components/WorkspaceTerminal.vue'
import { sessionRuntime } from '../session-runtime/session-runtime'
import { saveSourcePreparation } from '../source-preparation'
import { useMarketplaceStore } from '@/modules/marketplace/stores/marketplace.store'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import * as authApi from '@/modules/auth/api'

vi.mock('@/modules/coding/monaco-adapter', () => ({
  createCodeEditor: vi.fn(async (_container: HTMLElement, options: Record<string, unknown>) => ({
    setValue: vi.fn(),
    getValue: vi.fn(() => String(options.value ?? '')),
    setLanguage: vi.fn(),
    setReadOnly: vi.fn(),
    focus: vi.fn(),
    layout: vi.fn(),
    dispose: vi.fn(),
  })),
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { id: 'workspace-main' }, query: {} }),
  useRouter: () => ({ push: vi.fn() }),
}))

const archivedBinding = {
  projectId: 'project-nexum',
  workspaceId: 'workspace-main',
  scenario: 'delivery',
  sessionId: 'delivery-workspace-main',
  textModelId: 'model-nexum',
  multimodalModelId: 'model-local',
  modelSnapshot: '{}',
  lastEventSequence: 0,
  status: 'ARCHIVED',
  sessionRoute: '/workspaces/workspace-main/session',
  repositories: [],
}

describe('SessionWorkbenchPage', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    window.localStorage.clear()
    window.sessionStorage.clear()
    resetMockApi()
    mockApiControl.setDelay(0)
  })

  afterEach(() => {
    sessionRuntime.deactivate()
    window.sessionStorage.clear()
  })

  it('does not restore a completed source preparation banner after refresh', async () => {
    saveSourcePreparation('workspace-main', { repositories: [
      { source: 'https://git.example.com/team/app.git', branch: 'main', directoryName: 'app', status: 'READY' },
    ] })
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockResolvedValue({
      projectId: 'project-nexum',
      workspaceId: 'workspace-main',
      scenario: 'delivery',
      sessionId: 'delivery-workspace-main',
      textModelId: 'model-nexum',
      multimodalModelId: 'model-local',
      modelSnapshot: '{}',
      lastEventSequence: 0,
      status: 'ACTIVE',
      sessionRoute: '/projects/project-nexum/workspaces/workspace-main/session',
      repositories: [{ source: 'https://git.example.com/team/app.git', branch: 'main', directoryName: 'app', status: 'PROCESSING' }],
    })

    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()

    expect(wrapper.find('[data-testid="source-preparation-status"]').exists()).toBe(false)
  })

  it('opens a recoverable cloud session for the workspace', () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.text()).toContain('云端会话')
    expect(wrapper.text()).toContain('服务端持久化')
    expect(wrapper.findComponent({ name: 'AgentPanel' }).exists()).toBe(true)
    expect(wrapper.text()).toContain('workspace-main')
  })

  it('keeps the workspace runtime target when the route page is unmounted', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()

    sessionRuntime.activate({
      key: 'workspace:workspace-main',
      sessionId: 'delivery-workspace-main',
      adapter: {} as ChatProtocolAdapter,
    })

    wrapper.unmount()

    expect(sessionRuntime.activeTarget.value?.key).toBe('workspace:workspace-main')
  })

  it('clears a foreign foreground target before loading another workspace', async () => {
    let resolveBinding!: (value: typeof archivedBinding) => void
    const deferred = new Promise<typeof archivedBinding>((resolve) => { resolveBinding = resolve })
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockImplementationOnce(() => deferred)
    sessionRuntime.activate({ key: 'workspace:workspace-old', sessionId: 'session-old', adapter: {} as ChatProtocolAdapter })

    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await Promise.resolve()

    expect(sessionRuntime.activeTarget.value).toBeNull()

    resolveBinding({ ...archivedBinding, status: 'ARCHIVED' })
    await flushPromises()
    wrapper.unmount()
  })

  it('does not synchronize personal Skills while opening the workspace session', async () => {
    const sync = vi.spyOn(sessionApi, 'syncWorkspacePersonalSkillsRequest')
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()

    expect(sync).not.toHaveBeenCalled()
    expect(wrapper.find('[data-testid="workspace-skill-sync"]').exists()).toBe(false)
  })

  it('shows a non-blocking version mismatch and keeps chat available', async () => {
    const pinia = createPinia()
    useMarketplaceStore(pinia).setPersonalSkillVersion(2)
    vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 2,
    })
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockResolvedValue({
      ...archivedBinding,
      status: 'ACTIVE',
      personalSkillVersion: 1,
    })
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [pinia],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()

    expect(wrapper.get('[data-testid="workspace-skill-sync"]').text()).toContain('个人 Skill 版本已变化')
    expect(wrapper.get('[data-testid="workspace-skill-sync"] button').text()).toContain('立即同步')
    expect(wrapper.findComponent({ name: 'AgentPanel' }).exists()).toBe(true)
  })

  it('syncs personal Skills only after clicking the button and clears the warning', async () => {
    const pinia = createPinia()
    useMarketplaceStore(pinia).setPersonalSkillVersion(2)
    vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 2,
    })
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockResolvedValue({
      ...archivedBinding,
      status: 'ACTIVE',
      personalSkillVersion: 1,
    })
    const sync = vi.spyOn(sessionApi, 'syncWorkspacePersonalSkillsRequest')
      .mockResolvedValue({ workspaceId: 'workspace-main', fingerprint: 'fingerprint-2', changed: true, skillVersion: 2 })
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [pinia],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()
    expect(sync).not.toHaveBeenCalled()
    const reload = vi.spyOn(window.location, 'reload').mockImplementation(() => {})
    vi.useFakeTimers()
    await wrapper.get('[data-testid="workspace-skill-sync"] button').trigger('click')
    await flushPromises()
    expect(sync).toHaveBeenCalledWith('workspace-main')

    const banner = wrapper.get('[data-testid="workspace-skill-sync"]')
    expect(banner.text()).toContain('同步成功')
    expect(banner.text()).toContain('正在刷新页面')
    expect(banner.get('button').text()).toContain('立即刷新')

    vi.advanceTimersByTime(1000)
    expect(reload).toHaveBeenCalledOnce()
    vi.useRealTimers()
    wrapper.unmount()
    reload.mockRestore()
  })

  it('keeps chat available when manual Skill sync fails and lets the user retry', async () => {
    const pinia = createPinia()
    useMarketplaceStore(pinia).setPersonalSkillVersion(2)
    vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 2,
    })
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockResolvedValue({
      ...archivedBinding,
      status: 'ACTIVE',
      personalSkillVersion: 1,
    })
    const sync = vi.spyOn(sessionApi, 'syncWorkspacePersonalSkillsRequest')
      .mockRejectedValueOnce(new Error('同步服务暂不可用'))
      .mockResolvedValue({ workspaceId: 'workspace-main', fingerprint: 'fingerprint-3', changed: true, skillVersion: 2 })
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [pinia],
        stubs: { RouterLink: true },
      },
    })

    await flushPromises()
    await wrapper.get('[data-testid="workspace-skill-sync"] button').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[data-testid="workspace-skill-sync"]').text()).toContain('同步服务暂不可用'))
    expect(wrapper.findComponent({ name: 'AgentPanel' }).exists()).toBe(true)

    await wrapper.get('[data-testid="workspace-skill-sync"] button').trigger('click')
    await vi.waitFor(() => expect(sync).toHaveBeenCalledTimes(2))
    await flushPromises()
    expect(wrapper.get('[data-testid="workspace-skill-sync"]').text()).toContain('刷新页面')
    wrapper.unmount()
  })

  it('queries the current user version and shows manual sync for a never-synced workspace binding', async () => {
    const pinia = createPinia()
    useAuthStore(pinia).currentUser = {
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发中心',
      permissionCodes: [], personalSkillVersion: 0,
    }
    const me = vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      ...useAuthStore(pinia).currentUser!,
      personalSkillVersion: 2,
    })
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockResolvedValue({
      ...archivedBinding,
      status: 'ACTIVE',
      personalSkillVersion: null,
    })
    const sync = vi.spyOn(sessionApi, 'syncWorkspacePersonalSkillsRequest')
    const wrapper = mount(SessionWorkbenchPage, {
      global: { plugins: [pinia], stubs: { RouterLink: true } },
    })
    await flushPromises()

    await vi.waitFor(() => expect(me).toHaveBeenCalled())
    expect(wrapper.find('[data-testid="workspace-skill-sync"]').exists()).toBe(true)
    expect(sync).not.toHaveBeenCalled()
  })

  it('opens the workspace editor drawer from the topbar toggle', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.find('[data-testid="toggle-editor"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="workspace-editor-drawer"] .tree-root').exists()).toBe(false)

    await wrapper.get('[data-testid="toggle-editor"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-editor-drawer"]').exists()).toBe(true))
    const drawer = wrapper.get('[data-testid="workspace-editor-drawer"]')
    expect(drawer.text()).toContain('工作区编辑器')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-editor-drawer"] .tree-root').exists()).toBe(true))
  })

  it('opens resources as a right drawer and keeps the terminal drawer independent', async () => {
    window.localStorage.clear()
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    expect(wrapper.find('[data-testid="resource-drawer"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="toggle-resources"]').exists()).toBe(false)
    expect(wrapper.find('.terminal-panel').attributes('style')).toContain('display: none')

    await wrapper.get('[data-testid="toggle-terminal"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('.terminal-panel').attributes('style') ?? '').not.toContain('display: none')
    expect(wrapper.findComponent(WorkspaceTerminal).exists()).toBe(true)
    expect(window.localStorage.getItem('nexum.session.rightPanel')).toBe('expanded')
  })

  it('opens the version drawer above the editor and closes it independently', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('[data-testid="toggle-editor"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="editor-versions-entry"]').trigger('click')

    expect(wrapper.find('[data-testid="workspace-editor-drawer"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="workspace-version-drawer"]').classes()).toContain('version-drawer-over-editor')

    await wrapper.get('[data-testid="workspace-version-drawer"] .app-drawer__close').trigger('click')

    expect(wrapper.find('[data-testid="workspace-version-drawer"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="workspace-editor-drawer"]').exists()).toBe(true)
  })

  it('opens the workspace detail drawer from the session topbar instead of the editor toolbar', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('[data-testid="toggle-editor"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="editor-detail-entry"]').exists()).toBe(false)
    await wrapper.get('[data-testid="session-detail-entry"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="workspace-drawer"]').exists()).toBe(true)
  })

  it('opens the workspace shared links drawer with the current workspace scope', async () => {
    const listShares = vi.spyOn(shareApi, 'listArticleSharesRequest').mockResolvedValue({
      items: [], page: 1, pageSize: 20, total: 0, totalPages: 0, hasNext: false,
    })
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    expect(listShares).not.toHaveBeenCalled()

    await wrapper.get('[data-testid="session-share-entry"]').trigger('click')
    await flushPromises()

    expect(listShares).toHaveBeenCalledWith({ type: 'workspace', id: 'workspace-main' }, { page: 1, pageSize: 20 })
    expect(wrapper.find('[data-testid="session-share-drawer"]').exists()).toBe(true)
  })

  it('shows a read-only archived state with a restore action instead of a composer', async () => {
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockResolvedValue({ ...archivedBinding })
    const restore = vi.spyOn(sessionApi, 'restoreSessionRequest').mockResolvedValue({ ...archivedBinding, status: 'ACTIVE' })
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()

    expect(wrapper.get('[data-testid="session-archived"]').text()).toContain('会话已归档')
    expect(wrapper.findComponent({ name: 'AgentPanel' }).exists()).toBe(false)

    await wrapper.get('[data-testid="restore-session"]').trigger('click')
    await flushPromises()
    expect(restore).toHaveBeenCalledWith('workspace-main')
  })

  it('asks for confirmation before archiving the session', async () => {
    const confirmSpy = vi.spyOn(ElMessageBox, 'confirm').mockRejectedValue('cancel')
    const archive = vi.spyOn(sessionApi, 'archiveSessionRequest')
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await flushPromises()

    await vi.waitFor(() => {
      expect(wrapper.findAll('button').some((button) => button.text() === '归档会话')).toBe(true)
    })
    const archiveButton = wrapper.findAll('button').find((button) => button.text() === '归档会话')
    await archiveButton?.trigger('click')
    await flushPromises()

    expect(confirmSpy).toHaveBeenCalled()
    expect(archive).not.toHaveBeenCalled()
  })

  it('renames a workspace from its context menu and updates the session surfaces', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-tab-workspace-main"]').exists()).toBe(true))

    await wrapper.get('[data-testid="workspace-tab-workspace-main"]').trigger('contextmenu', { clientX: 120, clientY: 80 })
    await wrapper.get('[data-testid="workspace-context-rename"]').trigger('click')
    expect(wrapper.find('[data-testid="workspace-rename-dialog"]').exists()).toBe(true)

    await wrapper.get('[data-testid="workspace-rename-dialog"] input').setValue('交付准备')
    await wrapper.get('[data-testid="rename-confirm"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-rename-dialog"]').exists()).toBe(false))

    expect(wrapper.get('[data-testid="session-title"]').text()).toContain('交付准备')
    expect(wrapper.get('[data-testid="workspace-tab-workspace-main"]').text()).toContain('交付准备')
  })

  it('dismisses the workspace context menu on outside pointer or Escape', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-tab-workspace-main"]').exists()).toBe(true))

    await wrapper.get('[data-testid="workspace-tab-workspace-main"]').trigger('contextmenu', { clientX: 120, clientY: 80 })
    expect(wrapper.find('[data-testid="workspace-context-menu"]').exists()).toBe(true)

    window.dispatchEvent(new PointerEvent('pointerdown'))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-testid="workspace-context-menu"]').exists()).toBe(false)

    await wrapper.get('[data-testid="workspace-tab-workspace-main"]').trigger('contextmenu', { clientX: 120, clientY: 80 })
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-testid="workspace-context-menu"]').exists()).toBe(false)
  })

  it('keeps the draft after a rename failure and allows retrying', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-tab-workspace-main"]').exists()).toBe(true))

    await wrapper.get('[data-testid="workspace-tab-workspace-main"]').trigger('contextmenu', { clientX: 120, clientY: 80 })
    await wrapper.get('[data-testid="workspace-context-rename"]').trigger('click')
    await wrapper.get('[data-testid="workspace-rename-dialog"] input').setValue('待重试名称')
    mockApiControl.failNext('/workspaces/workspace-main/name', new ApiError(409, 'CONFLICT', '工作区名称已存在'))

    await wrapper.get('[data-testid="rename-confirm"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.get('[role="alert"]').text()).toContain('工作区名称已存在'))
    expect(wrapper.get('[data-testid="workspace-rename-dialog"] input').element).toHaveProperty('value', '待重试名称')

    await wrapper.get('[data-testid="rename-confirm"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-rename-dialog"]').exists()).toBe(false))
    expect(wrapper.get('[data-testid="session-title"]').text()).toContain('待重试名称')
  })

  it('resizes the terminal drawer by dragging its edge and persists the width', async () => {
    window.localStorage.clear()
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await wrapper.get('[data-testid="toggle-terminal"]').trigger('click')

    const handle = wrapper.get('[data-testid="terminal-resize-handle"]')
    await handle.trigger('pointerdown', { clientX: 900 })
    window.dispatchEvent(new PointerEvent('pointermove', { clientX: 600 }))
    window.dispatchEvent(new PointerEvent('pointerup'))
    await wrapper.vm.$nextTick()

    expect(wrapper.get('.terminal-panel').attributes('style')).toContain('width: 424px')
    expect(window.localStorage.getItem('nexum.session.terminalWidth')).toBe('424')

    await handle.trigger('dblclick')
    expect(wrapper.get('.terminal-panel').attributes('style')).toContain('width: 704px')
  })
})

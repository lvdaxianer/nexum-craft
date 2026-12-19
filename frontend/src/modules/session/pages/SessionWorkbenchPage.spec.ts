import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessageBox } from 'element-plus'
import { ApiError } from '@/api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import * as sessionApi from '../api'
import SessionWorkbenchPage from './SessionWorkbenchPage.vue'
import WorkspaceTerminal from '../components/WorkspaceTerminal.vue'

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
    resetMockApi()
    mockApiControl.setDelay(0)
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
    expect(wrapper.find('.terminal-panel').attributes('style')).toContain('display: none')

    await wrapper.get('[data-testid="toggle-resources"]').trigger('click')
    expect(wrapper.get('[data-testid="resource-drawer"]').text()).toContain('工作区资源')
    expect(wrapper.get('[data-testid="resource-drawer"]').text()).toContain('references/')

    await wrapper.get('[data-testid="toggle-terminal"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('.terminal-panel').attributes('style') ?? '').not.toContain('display: none')
    expect(wrapper.findComponent(WorkspaceTerminal).exists()).toBe(true)
    expect(window.localStorage.getItem('nexum.session.rightPanel')).toBe('expanded')

    await wrapper.get('[data-testid="toggle-resources"]').trigger('click')
    expect(wrapper.find('[data-testid="resource-drawer"]').exists()).toBe(false)
    expect(wrapper.get('.terminal-panel').attributes('style') ?? '').not.toContain('display: none')
  })

  it('opens the version drawer above resources and returns to resources on close', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })

    await wrapper.get('[data-testid="toggle-resources"]').trigger('click')
    await wrapper.get('[data-testid="workspace-version-entry"]').trigger('click')

    expect(wrapper.find('[data-testid="resource-drawer"]').exists()).toBe(true)
    expect(wrapper.find('[data-testid="workspace-version-drawer"]').exists()).toBe(true)

    await wrapper.get('[data-testid="workspace-version-drawer"] .app-drawer__close').trigger('click')

    expect(wrapper.find('[data-testid="workspace-version-drawer"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="resource-drawer"]').exists()).toBe(true)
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

  it('opens the clone action only from a workspace tab context menu', async () => {
    const wrapper = mount(SessionWorkbenchPage, {
      global: {
        plugins: [createPinia()],
        stubs: { RouterLink: true },
      },
    })
    await vi.waitFor(() => expect(wrapper.find('[data-testid="workspace-tab-workspace-main"]').exists()).toBe(true))

    await wrapper.get('[data-testid="workspace-tab-workspace-main"]').trigger('contextmenu', { clientX: 120, clientY: 80 })
    expect(wrapper.get('[data-testid="workspace-context-menu"]').text()).toContain('克隆会话')

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()
    expect(wrapper.find('[data-testid="workspace-context-menu"]').exists()).toBe(false)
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
    expect(wrapper.find('[data-testid="workspace-rename-dialog"]').exists()).toBe(false)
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

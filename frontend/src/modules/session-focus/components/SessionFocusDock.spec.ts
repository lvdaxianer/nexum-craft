import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { SessionMonitorItem } from '../types'
import { useSessionMonitorStore } from '../monitor.store'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import SessionFocusDock from './SessionFocusDock.vue'

const fakeHub = {
  ingest: vi.fn(),
  syncSubscriptions: vi.fn(),
  activeBackgroundStreamCount: () => 0,
  dispose: vi.fn(),
}

vi.mock('../progress-hub-runtime', () => ({
  getSessionProgressHub: () => fakeHub,
  resetSessionProgressHub: vi.fn(),
}))

const permissionControllerMocks = vi.hoisted(() => ({
  start: vi.fn(),
  stop: vi.fn(),
  factory: vi.fn(),
}))

vi.mock('../permission-notification-controller', () => ({
  createPermissionNotificationController: (options: unknown) => {
    permissionControllerMocks.factory(options)
    return { start: permissionControllerMocks.start, stop: permissionControllerMocks.stop }
  },
}))

vi.mock('../api', () => ({
  listSessionMonitors: vi.fn(async () => ({ items: [], page: 0, pageSize: 10, hasNext: false })),
}))

const WS_ID = '1a2b3c40-7777-4888-8999-000011112222'
const Q_ID = '9b7c9d10-1111-4222-8333-444455556666'

/**
 * 构造测试监控行。
 *
 * @param key 监控稳定键
 * @param kind 来源类型
 * @param workspaceId 工作区 ID
 * @param quickId 快速会话平台 ID
 * @param title 显示标题
 * @returns 监控行
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function row(key: string, kind: 'WORKSPACE' | 'QUICK', workspaceId: string | null, quickId: string | null, title: string): SessionMonitorItem {
  return {
    key, kind, projectId: kind === 'WORKSPACE' ? 'p-1' : null, workspaceId, conversationSessionId: quickId,
    title, status: 'RUNNING', progressText: '运行中', pendingCount: 0,
    taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false,
  }
}

/**
 * 挂载无抽屉的 SessionFocusDock 测试实例并挂到真实 document。
 *
 * @param initialPath 初始路由地址
 * @param items 可选监控列表种子
 * @param enableMonitor 是否开启监控轮询与授权通知
 * @returns 包装器、路由与监控 Store
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
async function mountDock(initialPath = '/projects?foo=bar', items?: SessionMonitorItem[], enableMonitor = false) {
  window.localStorage.clear()
  const pinia = createPinia()
  setActivePinia(pinia)
  const store = useSessionMonitorStore(pinia)
  const auth = useAuthStore(pinia)
  auth.currentUser = {
    id: 'dock-test-user', name: '测试用户', username: 'tester', roleName: '操作员',
    departmentName: '研发', permissionCodes: [],
  }
  store.items = items ?? [
    row(`workspace:${WS_ID}`, 'WORKSPACE', WS_ID, null, '工作区权限会话'),
    row(`quick:${Q_ID}`, 'QUICK', null, Q_ID, '快速 SQL 会话'),
  ]
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/projects', name: 'projects', component: { render: () => null } },
      { path: '/workspaces/:id/session', name: 'session-workbench', component: { render: () => null } },
      { path: '/sessions', name: 'sessions', component: { render: () => null } },
    ],
  })
  await router.push(initialPath)
  await router.isReady()

  const container = document.createElement('div')
  document.body.appendChild(container)
  const wrapper = mount(SessionFocusDock, {
    attachTo: container,
    props: { enableMonitor },
    global: { plugins: [pinia, router] },
  })
  const rawUnmount = wrapper.unmount.bind(wrapper)
  wrapper.unmount = () => { rawUnmount(); container.remove() }
  await flushPromises()
  return { wrapper, router, store }
}

describe('SessionFocusDock direct full-page navigation without drawer', () => {
  beforeEach(() => {
    fakeHub.syncSubscriptions.mockClear()
    permissionControllerMocks.start.mockClear()
    permissionControllerMocks.stop.mockClear()
    permissionControllerMocks.factory.mockClear()
  })

  it('never renders a drawer and clicking rows navigates to workbench or quick session routes', async () => {
    const { wrapper, router } = await mountDock('/projects?foo=bar')
    expect(wrapper.find('aside.session-focus-drawer').exists()).toBe(false)
    expect(document.querySelector('aside.session-focus-drawer')).toBeNull()

    await wrapper.get(`[data-session-key="workspace:${WS_ID}"]`).trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe(`/workspaces/${WS_ID}/session`)
    expect(router.currentRoute.value.query.focusSession).toBeUndefined()
    expect(wrapper.find('aside.session-focus-drawer').exists()).toBe(false)
    expect(wrapper.get(`[data-session-key="workspace:${WS_ID}"]`).classes()).toContain('is-active')

    await wrapper.get(`[data-session-key="quick:${Q_ID}"]`).trigger('click')
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/sessions')
    expect(router.currentRoute.value.query.session).toBe(Q_ID)
    expect(router.currentRoute.value.query.focusSession).toBeUndefined()
    expect(wrapper.find('aside.session-focus-drawer').exists()).toBe(false)
    wrapper.unmount()
  })

  it('clicking an already displayed session stays on page without creating any drawer DOM', async () => {
    const { wrapper, router } = await mountDock(`/sessions?session=${Q_ID}`)
    expect(wrapper.get(`[data-session-key="quick:${Q_ID}"]`).classes()).toContain('is-active')
    const historyLengthBefore = window.history.length
    await wrapper.get(`[data-session-key="quick:${Q_ID}"]`).trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.path).toBe('/sessions')
    expect(router.currentRoute.value.query.session).toBe(Q_ID)
    expect(router.currentRoute.value.query.focusSession).toBeUndefined()
    expect(window.history.length).toBe(historyLengthBefore)
    expect(document.querySelector('aside.session-focus-drawer')).toBeNull()
    wrapper.unmount()
  })

  it('redirects legacy focusSession URLs to canonical session routes and strips invalid legacy values', async () => {
    const quickLegacy = await mountDock(`/sessions?focusSession=quick:${Q_ID}`)
    await flushPromises()
    expect(quickLegacy.router.currentRoute.value.path).toBe('/sessions')
    expect(quickLegacy.router.currentRoute.value.query.session).toBe(Q_ID)
    expect(quickLegacy.router.currentRoute.value.query.focusSession).toBeUndefined()
    quickLegacy.wrapper.unmount()

    const wsLegacy = await mountDock(`/projects?foo=bar&focusSession=workspace:${WS_ID}`)
    await flushPromises()
    expect(wsLegacy.router.currentRoute.value.path).toBe(`/workspaces/${WS_ID}/session`)
    expect(wsLegacy.router.currentRoute.value.query.focusSession).toBeUndefined()
    wsLegacy.wrapper.unmount()

    const badLegacy = await mountDock(`/projects?foo=bar&focusSession=bad-value`)
    await flushPromises()
    expect(badLegacy.router.currentRoute.value.path).toBe('/projects')
    expect(badLegacy.router.currentRoute.value.query.foo).toBe('bar')
    expect(badLegacy.router.currentRoute.value.query.focusSession).toBeUndefined()
    expect(badLegacy.wrapper.find('aside.session-focus-drawer').exists()).toBe(false)
    badLegacy.wrapper.unmount()
  })

  it('permission notification openTarget navigates to full session page and lifecycle stops on unmount', async () => {
    const { wrapper, router } = await mountDock('/projects?foo=bar', undefined, true)
    expect(permissionControllerMocks.factory).toHaveBeenCalledTimes(1)
    expect(permissionControllerMocks.start).toHaveBeenCalledTimes(1)

    const options = permissionControllerMocks.factory.mock.calls[0]?.[0] as { openTarget: (key: string) => void }
    options.openTarget(`quick:${Q_ID}`)
    await flushPromises()
    expect(router.currentRoute.value.path).toBe('/sessions')
    expect(router.currentRoute.value.query.session).toBe(Q_ID)
    expect(router.currentRoute.value.query.focusSession).toBeUndefined()
    expect(wrapper.find('aside.session-focus-drawer').exists()).toBe(false)

    wrapper.unmount()
    expect(permissionControllerMocks.stop).toHaveBeenCalledTimes(1)
  })
})

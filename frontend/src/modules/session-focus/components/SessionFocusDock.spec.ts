import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ElMessage } from 'element-plus'
import type { SessionMonitorItem } from '../types'
import { useSessionMonitorStore } from '../monitor.store'
import SessionFocusDock from './SessionFocusDock.vue'

const fakeHub = {
  ingest: vi.fn(),
  syncSubscriptions: vi.fn(),
  wrapAdapterWithTap: (_key: string, adapter: unknown) => adapter,
  activeBackgroundStreamCount: () => 0,
  dispose: vi.fn(),
}

vi.mock('../progress-hub-runtime', () => ({
  getSessionProgressHub: () => fakeHub,
  resetSessionProgressHub: vi.fn(),
}))

const WS_ID = '1a2b3c40-7777-4888-8999-000011112222'
const Q_ID = '9b7c9d10-1111-4222-8333-444455556666'

function row(key: string, kind: 'WORKSPACE' | 'QUICK', workspaceId: string | null, quickId: string | null, title: string): SessionMonitorItem {
  return {
    key, kind, projectId: kind === 'WORKSPACE' ? 'p-1' : null, workspaceId, conversationSessionId: quickId,
    title, status: 'RUNNING', progressText: '运行中', pendingCount: 0,
    taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false,
  }
}

async function mountDock(initialPath = '/projects?foo=bar', items?: SessionMonitorItem[], viewportWidth = 1440) {
  window.localStorage.clear()
  window.innerWidth = viewportWidth
  const pinia = createPinia()
  setActivePinia(pinia)
  const store = useSessionMonitorStore(pinia)
  store.items = items ?? [
    row(`workspace:${WS_ID}`, 'WORKSPACE', WS_ID, null, '工作区权限会话'),
    row(`quick:${Q_ID}`, 'QUICK', null, Q_ID, '快速 SQL 会话'),
  ]
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/projects', component: { render: () => null } },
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
    props: { enableMonitor: false },
    global: {
      plugins: [pinia, router],
      stubs: { SessionFocusChatHost: true },
    },
  })
  const rawUnmount = wrapper.unmount.bind(wrapper)
  wrapper.unmount = () => { rawUnmount(); container.remove() }
  await flushPromises()
  return { wrapper, router, store }
}

describe('SessionFocusDock linked position, native drawer shell and URL sync', () => {
  beforeEach(() => {
    fakeHub.syncSubscriptions.mockClear()
    ElMessage.closeAll()
  })

  it('drawer closed keeps persistent aside DOM; clicking row opens drawer and pushes focusSession URL', async () => {
    const { wrapper, router, store } = await mountDock()
    const drawer = wrapper.get('aside.session-focus-drawer')
    expect(drawer.attributes('aria-modal')).toBe('false')
    expect(drawer.classes()).not.toContain('is-open')

    await wrapper.get(`[data-session-key="workspace:${WS_ID}"]`).trigger('click')
    await flushPromises()

    expect(wrapper.get('aside.session-focus-drawer').classes()).toContain('is-open')
    expect(router.currentRoute.value.query.focusSession).toBe(`workspace:${WS_ID}`)
    expect(router.currentRoute.value.query.foo).toBe('bar')
    expect(store.cacheState.drawerOpen).toBe(true)

    await wrapper.get('[data-testid="close-focus-drawer"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('aside.session-focus-drawer').classes()).not.toContain('is-open')
    expect(router.currentRoute.value.query.focusSession).toBeUndefined()
    expect(wrapper.get('aside.session-focus-drawer').element.isConnected).toBe(true)
    wrapper.unmount()
  })

  it('supports browser back closing after push-open and Escape closing without removing drawer DOM', async () => {
    const { wrapper, router } = await mountDock('/projects?foo=bar')
    await wrapper.get(`[data-session-key="quick:${Q_ID}"]`).trigger('click')
    await flushPromises()
    expect(wrapper.get('aside.session-focus-drawer').classes()).toContain('is-open')

    router.back()
    await flushPromises()
    await new Promise((r) => setTimeout(r, 30))
    await flushPromises()
    expect(wrapper.get('aside.session-focus-drawer').classes()).not.toContain('is-open')

    await wrapper.get(`[data-session-key="quick:${Q_ID}"]`).trigger('click')
    await flushPromises()
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await flushPromises()
    expect(wrapper.get('aside.session-focus-drawer').classes()).not.toContain('is-open')
    expect(wrapper.find('aside.session-focus-drawer').exists()).toBe(true)
    wrapper.unmount()
  })

  it('restores open drawer from initial focusSession deep link query', async () => {
    const { wrapper } = await mountDock(`/projects?focusSession=quick:${Q_ID}`)
    expect(wrapper.get('aside.session-focus-drawer').classes()).toContain('is-open')
    expect(wrapper.get('.session-focus-drawer__title').text()).toContain('快速 SQL 会话')
    wrapper.unmount()
  })

  it('does not duplicate a session already shown on its full workbench page and focuses page chat instead', async () => {
    const { wrapper, router } = await mountDock(`/workspaces/${WS_ID}/session`)
    await wrapper.get(`[data-session-key="workspace:${WS_ID}"]`).trigger('click')
    await flushPromises()

    expect(router.currentRoute.value.query.focusSession).toBeUndefined()
    expect(wrapper.get('aside.session-focus-drawer').classes()).not.toContain('is-open')
    wrapper.unmount()
  })

  it('temporarily collapses mini card when narrow viewport and drawer open without overwriting preference', async () => {
    const { wrapper } = await mountDock('/projects?foo=bar', undefined, 1000)
    await wrapper.get(`[data-session-key="workspace:${WS_ID}"]`).trigger('click')
    await flushPromises()

    expect(wrapper.get('[data-testid="session-mini-card"]').classes()).toContain('is-collapsed')
    expect(window.localStorage.getItem('nexum.sessionFocus.cardCollapsed')).toBeNull()
    wrapper.unmount()
  })
})

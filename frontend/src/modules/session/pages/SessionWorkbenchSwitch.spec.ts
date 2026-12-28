import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import SessionWorkbenchPage from './SessionWorkbenchPage.vue'
import { sessionRuntime } from '../session-runtime/session-runtime'
import * as sessionApi from '../api'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { SessionBindingRecord } from '../api'

const routeState = vi.hoisted(() => ({
  params: { id: 'workspace-a' },
  query: {} as Record<string, unknown>,
}))

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/api')>()
  return { ...actual, isHttpApiMode: true }
})

vi.mock('vue-router', async () => {
  const { reactive } = await import('vue')
  const reactiveParams = reactive(routeState.params)
  routeState.params = reactiveParams
  return {
    useRoute: () => routeState,
    useRouter: () => ({ push: vi.fn() }),
  }
})

vi.mock('@/modules/coding/monaco-adapter', () => ({
  createCodeEditor: vi.fn(async () => ({
    setValue: vi.fn(), getValue: vi.fn(() => ''), setLanguage: vi.fn(),
    setReadOnly: vi.fn(), focus: vi.fn(), layout: vi.fn(), dispose: vi.fn(),
  })),
}))

function binding(workspaceId: string): SessionBindingRecord {
  return {
    projectId: 'project-1',
    workspaceId,
    scenario: 'delivery',
    sessionId: `session-${workspaceId}`,
    textModelId: 'model-1',
    multimodalModelId: 'model-2',
    modelSnapshot: '{}',
    lastEventSequence: 0,
    status: 'ACTIVE',
    sessionRoute: `/workspaces/${workspaceId}/session`,
    repositories: [],
  }
}

function mountWorkbench() {
  return mount(SessionWorkbenchPage, {
    global: {
      plugins: [createPinia()],
      stubs: {
        RouterLink: true,
        AgentPanel: { name: 'AgentPanel', template: '<div data-testid="mock-agent-panel" />' },
        WorkspaceTerminal: true,
        WorkspaceDrawer: true,
        WorkspaceTabStrip: true,
        WorkspaceVersionDrawer: true,
        WorkspaceEditorDrawer: true,
      },
    },
  })
}

describe('SessionWorkbenchPage smooth workspace switching (http mode)', () => {
  beforeEach(() => {
    routeState.params.id = 'workspace-a'
    window.localStorage.clear()
    window.sessionStorage.clear()
    sessionRuntime.deactivate()
  })

  afterEach(() => {
    sessionRuntime.deactivate()
  })

  it('keeps the slot and covered own target until the next workspace binding is ready', async () => {
    let resolveSecond!: (value: SessionBindingRecord) => void
    vi.spyOn(sessionApi, 'getSessionBindingRequest').mockImplementation((id: string) => {
      if (id === 'workspace-b') {
        return new Promise<SessionBindingRecord>((resolve) => { resolveSecond = resolve })
      }
      return Promise.resolve(binding('workspace-a'))
    })
    vi.spyOn(sessionApi, 'createSessionNexumAdapter').mockImplementation((id: string) => ({
      id, dispose: vi.fn(),
    } as unknown as ChatProtocolAdapter))

    const wrapper = mountWorkbench()
    await flushPromises()
    expect(sessionRuntime.activeTarget.value?.key).toBe('workspace:workspace-a')
    const slot = wrapper.get('[data-testid="session-runtime-slot"]').element

    await wrapper.setProps({})
    routeState.params.id = 'workspace-b'
    await flushPromises()
    await new Promise((resolve) => setTimeout(resolve, 20))
    await flushPromises()

    const slotDuringSwitch = wrapper.find('[data-testid="session-runtime-slot"]')
    expect(slotDuringSwitch.exists()).toBe(true)
    expect(slotDuringSwitch.element).toBe(slot)
    expect(wrapper.find('[data-testid="mock-agent-panel"]').exists()).toBe(false)
    expect(sessionRuntime.activeTarget.value?.key).toBe('workspace:workspace-a')
    expect(slotDuringSwitch.attributes('inert')).toBeDefined()

    resolveSecond(binding('workspace-b'))
    await flushPromises()

    expect(sessionRuntime.activeTarget.value?.key).toBe('workspace:workspace-b')
    expect(wrapper.find('[data-testid="session-runtime-mask"]').exists()).toBe(false)
    wrapper.unmount()
  })
})

import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import type { QuickSessionRecord } from '../quick-session-api'
import { resetMockApi, mockApiControl } from '@/api/mock-api'
import SessionModePage from './SessionModePage.vue'
import { useSessionStore } from '../stores/session.store'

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
          template: '<section data-testid="session-list-pane">会话列表列</section>',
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
})

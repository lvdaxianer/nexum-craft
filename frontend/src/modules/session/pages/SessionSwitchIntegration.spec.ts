import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { defineComponent, nextTick } from 'vue'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { QuickSessionPage, QuickSessionRecord } from '../quick-session-api'
import * as quickSessionApi from '../quick-session-api'
import * as sessionApi from '../api'
import { mockApiControl, resetMockApi } from '@/api/mock-api'
import SessionModePage from './SessionModePage.vue'
import { sessionRuntime } from '../session-runtime/session-runtime'
import { createMemoryHistory, createRouter } from 'vue-router'
import PlatformLayout from '@/layouts/PlatformLayout.vue'

const firstSession: QuickSessionRecord = {
  id: 'switch-session-1',
  title: '第一个会话',
  titleSource: 'DEFAULT',
  status: 'ACTIVE',
  workspaceId: 'switch-workspace-1',
  forkedFromId: null,
  lastMessageAt: null,
  updatedAt: '2026-12-28T08:00:00Z',
  messageSummary: '旧会话内容',
  tags: [],
}

const secondSession: QuickSessionRecord = {
  ...firstSession,
  id: 'switch-session-2',
  title: '第二个会话',
  workspaceId: 'switch-workspace-2',
  updatedAt: '2026-12-28T08:01:00Z',
  messageSummary: '新会话内容',
}

const adapter = {} as ChatProtocolAdapter

function createPage(): QuickSessionPage {
  return {
    items: [firstSession, secondSession],
    page: 1,
    pageSize: 20,
    total: 2,
    totalPages: 1,
    hasNext: false,
  }
}

function createSessionRouter() {
  return createRouter({
    history: createMemoryHistory(),
    routes: [{
      path: '/',
      component: PlatformLayout,
      children: [{ path: 'sessions', name: 'sessions', component: SessionModePage }],
    }],
  })
}

async function settleUi(): Promise<void> {
  await flushPromises()
  await nextTick()
  await new Promise((resolve) => setTimeout(resolve, 0))
  await flushPromises()
  await nextTick()
}

describe('session switching composition', () => {
  let wrapper: ReturnType<typeof mount> | null = null

  beforeEach(() => {
    resetMockApi()
    mockApiControl.setDelay(0)
    vi.spyOn(quickSessionApi, 'listSessionsRequest').mockResolvedValue(createPage())
    vi.spyOn(quickSessionApi, 'getQuickSessionRequest').mockImplementation(async (sessionId) => {
      return sessionId === secondSession.id ? secondSession : firstSession
    })
    vi.spyOn(sessionApi, 'createQuickSessionNexumAdapter').mockReturnValue(adapter)
  })

  afterEach(() => {
    wrapper?.unmount()
    wrapper = null
    sessionRuntime.deactivate()
    document.querySelector('#session-runtime-stash')?.remove()
    vi.restoreAllMocks()
  })

  it('keeps one chat surface and renders the selected session after a list click', async () => {
    const router = createSessionRouter()
    await router.push('/sessions?session=switch-session-1')
    await router.isReady()

    const Root = defineComponent({ template: '<RouterView />' })
    wrapper = mount(Root, {
      attachTo: document.body,
      global: {
        plugins: [createPinia(), router],
        stubs: {
          AppSidebar: true,
          AppHeader: true,
          SessionFocusDock: true,
          SessionTagRail: true,
          AgentChatSurface: {
            name: 'AgentChatSurface',
            props: ['sessionId'],
            template: '<nexum-chat :session-id="sessionId" />',
          },
        },
      },
    })

    await settleUi()
    expect(wrapper.findAll('nexum-chat')).toHaveLength(1)
    expect(wrapper.find('nexum-chat').attributes('session-id')).toBe(firstSession.id)

    await wrapper.get(`[data-session-id="${secondSession.id}"] .session-row__select`).trigger('click')
    await settleUi()

    expect(router.currentRoute.value.query.session).toBe(secondSession.id)
    expect(wrapper.findAll('nexum-chat')).toHaveLength(1)
    expect(wrapper.find('nexum-chat').attributes('session-id')).toBe(secondSession.id)

    const firstClick = wrapper.get(`[data-session-id="${firstSession.id}"] .session-row__select`).trigger('click')
    const secondClick = wrapper.get(`[data-session-id="${secondSession.id}"] .session-row__select`).trigger('click')
    await Promise.all([firstClick, secondClick])
    await settleUi()

    expect(router.currentRoute.value.query.session).toBe(secondSession.id)
    expect(wrapper.findAll('nexum-chat')).toHaveLength(1)
    expect(wrapper.find('nexum-chat').attributes('session-id')).toBe(secondSession.id)

    await wrapper.get(`[data-session-id="${secondSession.id}"] .session-row__select`).trigger('click')
    await settleUi()

    expect(router.currentRoute.value.query.session).toBe(secondSession.id)
    expect(wrapper.findAll('nexum-chat')).toHaveLength(1)
  })
})

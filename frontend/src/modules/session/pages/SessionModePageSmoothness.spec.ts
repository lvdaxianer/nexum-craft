import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import { apiClient } from '@/api'
import { resetMockApi } from '@/api/mock-api'
import SessionModePage from './SessionModePage.vue'
import { useSessionStore } from '../stores/session.store'
import * as authApi from '@/modules/auth/api'
import { meRequest } from '@/modules/auth/api'

describe('SessionModePage smooth switching', () => {
  beforeEach(() => {
    vi.restoreAllMocks()
    resetMockApi()
  })

  it('passes skipGlobalLoading on /auth/me requests so slow network never pops a fullscreen mask', async () => {
    const getSpy = vi.spyOn(apiClient, 'get').mockResolvedValue({
      id: 'u1', username: 'admin', displayName: '管理员', roleNames: ['管理员'], departmentName: '研发', permissionCodes: [], roleCodes: [],
    } as never)
    await meRequest()
    expect(getSpy).toHaveBeenCalledWith('/auth/me', expect.objectContaining({ skipGlobalLoading: true }))
  })

  it('only reloads session list on filter/page change and queries /auth/me once per switched session', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/sessions', name: 'sessions', component: SessionModePage },
        { path: '/sessions/archive', name: 'session-archive', component: SessionModePage },
      ],
    })
    await router.push('/sessions?session=quick-session-1')
    await router.isReady()
    const pinia = createPinia()
    const store = useSessionStore(pinia)
    const loadSessionsSpy = vi.spyOn(store, 'loadSessions')
    const loadTagsSpy = vi.spyOn(store, 'loadTags')
    const meSpy = vi.spyOn(authApi, 'meRequest').mockResolvedValue({
      id: 'user-1', name: '管理员', username: 'admin', email: '', roleName: '管理员', departmentName: '研发',
      permissionCodes: [], personalSkillVersion: 1,
    })

    const wrapper = mount(SessionModePage, {
      global: {
        plugins: [pinia, router],
        stubs: {
          SessionTagRail: { template: '<aside />' },
          SessionListPane: { props: ['activeSessionId', 'archived', 'createPending'], template: '<section />' },
          SessionChatPane: { props: ['sessionId', 'readOnly', 'composerDisabledHint', 'reloadToken'], template: '<main />' },
        },
      },
    })
    await flushPromises()

    const initialSessionsLoads = loadSessionsSpy.mock.calls.length
    expect(loadTagsSpy).toHaveBeenCalledTimes(1)
    expect(meSpy).toHaveBeenCalledTimes(1)

    await router.push('/sessions?session=quick-session-2')
    await flushPromises()

    // 切换会话不重拉会话列表和标签列表，仅触发一次用户版本检查
    expect(loadSessionsSpy).toHaveBeenCalledTimes(initialSessionsLoads)
    expect(loadTagsSpy).toHaveBeenCalledTimes(1)
    expect(meSpy).toHaveBeenCalledTimes(2)

    await router.push('/sessions?session=quick-session-2&q=接口')
    await flushPromises()

    // 搜索条件变化只重拉会话列表，不重拉标签列表
    expect(loadSessionsSpy.mock.calls.length).toBeGreaterThan(initialSessionsLoads)
    expect(loadTagsSpy).toHaveBeenCalledTimes(1)
    expect(meSpy).toHaveBeenCalledTimes(2)
    wrapper.unmount()
  })
})

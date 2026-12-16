import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import * as auditApi from '../api'
import AuditLogPage from './AuditLogPage.vue'

describe('AuditLogPage', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('shows paginated audit entries and opens an entry detail', async () => {
    const getAuditLogs = vi.spyOn(auditApi, 'getAuditLogs').mockResolvedValue({
      items: [{ id: 'audit-001', auditType: 'OPERATION', actorAccount: 'linmo', actionCode: 'WORKSPACE_CREATED', targetType: 'WORKSPACE', targetId: 'workspace-1', time: '2026-12-02 15:42:10', actor: '林墨', action: '创建工作区', target: '主线开发', scope: '工作区', result: 'success', details: '创建完成', ip: '127.0.0.1', userAgent: 'Chrome', traceId: 'trace-1' }],
      page: 1,
      pageSize: 20,
      total: 1,
      totalPages: 1,
    })
    vi.spyOn(auditApi, 'getAuditDetail').mockResolvedValue({ id: 'audit-001', auditType: 'OPERATION', actorAccount: 'linmo', actionCode: 'WORKSPACE_CREATED', targetType: 'WORKSPACE', targetId: 'workspace-1', time: '2026-12-02 15:42:10', actor: '林墨', action: '创建工作区', target: '主线开发', scope: '工作区', result: 'success', details: '创建完成', ip: '127.0.0.1', userAgent: 'Chrome', traceId: 'trace-1' })
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/audit', component: AuditLogPage }],
    })
    await router.push('/audit')
    await router.isReady()

    const wrapper = mount(AuditLogPage, {
      global: {
        plugins: [createPinia(), router],
        stubs: { RouterLink: { template: '<a><slot /></a>' } },
      },
    })

    expect(wrapper.get('h1').text()).toBe('审计记录')
    await vi.waitFor(() => expect(wrapper.text()).toContain('林墨'))
    expect(wrapper.text()).toContain('第 1 页')
    expect(wrapper.get('[data-testid="audit-tab-operation"]').attributes('aria-selected')).toBe('true')
    expect(getAuditLogs).toHaveBeenCalledWith(expect.objectContaining({ auditType: 'OPERATION', pageSize: 20 }))
    const operationRow = wrapper.get('[data-audit-id="audit-001"]')
    expect(operationRow.text()).toContain('操作')
    expect(operationRow.text()).toContain('linmo')
    expect(operationRow.text()).toContain('127.0.0.1')
    expect(operationRow.text()).toContain('trace-1')
    expect(operationRow.attributes('aria-label')).toContain('创建工作区')

    await operationRow.trigger('click')
    expect(wrapper.text()).toContain('操作详情')
    expect(wrapper.text()).toContain('创建工作区')
  })

  it('shows login type, account, client IP, and trace id in the list summary', async () => {
    vi.spyOn(auditApi, 'getAuditLogs').mockResolvedValue({
      items: [{ id: 'login-001', auditType: 'LOGIN', actorAccount: 'admin', actionCode: 'LOGIN_SUCCESS', targetType: 'AUTH_SESSION', targetId: 'session-1', time: '2026-12-17 09:10:11', actor: '平台管理员', action: '登录成功', target: '平台登录', scope: '登录会话', result: 'success', details: '登录成功', ip: '10.0.0.8', userAgent: 'Chrome', traceId: 'trace-login-1' }],
      page: 1,
      pageSize: 20,
      total: 1,
      totalPages: 1,
    })
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/audit', component: AuditLogPage }] })
    await router.push('/audit?type=LOGIN')
    await router.isReady()

    const wrapper = mount(AuditLogPage, { global: { plugins: [createPinia(), router] } })

    await vi.waitFor(() => expect(wrapper.get('[data-audit-id="login-001"]')).toBeTruthy())
    const loginRow = wrapper.get('[data-audit-id="login-001"]')
    expect(loginRow.text()).toContain('登录')
    expect(loginRow.text()).toContain('登录成功')
    expect(loginRow.text()).toContain('admin')
    expect(loginRow.text()).toContain('10.0.0.8')
    expect(loginRow.text()).toContain('trace-login-1')
    expect(loginRow.attributes('aria-label')).toContain('平台管理员')
  })

  it('switches between login and operation tabs through the real audit type query', async () => {
    const getAuditLogs = vi.spyOn(auditApi, 'getAuditLogs').mockResolvedValue({ items: [], page: 1, pageSize: 20, total: 0, totalPages: 0 })
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/audit', component: AuditLogPage }] })
    await router.push('/audit')
    await router.isReady()

    const wrapper = mount(AuditLogPage, { global: { plugins: [createPinia(), router] } })
    await vi.waitFor(() => expect(getAuditLogs).toHaveBeenCalled())

    await wrapper.get('[data-testid="audit-tab-login"]').trigger('click')
    await vi.waitFor(() => expect(getAuditLogs).toHaveBeenLastCalledWith(expect.objectContaining({ auditType: 'LOGIN', page: 1, pageSize: 20 })))
    expect(wrapper.get('[data-testid="audit-tab-login"]').attributes('aria-selected')).toBe('true')
    await vi.waitFor(() => expect(router.currentRoute.value.query.type).toBe('LOGIN'))
  })

  it('restores type, keyword, result, and page filters from the URL', async () => {
    const getAuditLogs = vi.spyOn(auditApi, 'getAuditLogs').mockResolvedValue({ items: [], page: 2, pageSize: 20, total: 0, totalPages: 0 })
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/audit', component: AuditLogPage }] })
    await router.push('/audit?type=LOGIN&q=密码&result=failed&page=2')
    await router.isReady()

    mount(AuditLogPage, { global: { plugins: [createPinia(), router] } })

    await vi.waitFor(() => expect(getAuditLogs).toHaveBeenCalledWith(expect.objectContaining({ auditType: 'LOGIN', keyword: '密码', result: 'failed', page: 2, pageSize: 20 })))
  })

  it('shows a retryable API error instead of local seed entries', async () => {
    const getAuditLogs = vi.spyOn(auditApi, 'getAuditLogs')
      .mockRejectedValueOnce(new Error('审计接口暂不可用'))
      .mockResolvedValueOnce({
        items: [{ id: 'audit-recovered', auditType: 'LOGIN', actorAccount: 'admin', actionCode: 'LOGIN_SUCCESS', targetType: 'AUTH_SESSION', targetId: 'session-1', time: '2026-12-16 09:10:11', actor: '平台管理员', action: '登录成功', target: '平台登录', scope: '登录会话', result: 'success', details: '恢复成功', ip: '127.0.0.1', userAgent: 'Chrome', traceId: 'trace-recovered' }],
        page: 1,
        pageSize: 20,
        total: 1,
        totalPages: 1,
      })
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/audit', component: AuditLogPage }] })
    await router.push('/audit')
    await router.isReady()

    const wrapper = mount(AuditLogPage, { global: { plugins: [createPinia(), router] } })

    await vi.waitFor(() => expect(wrapper.get('[role="alert"]').text()).toContain('审计接口暂不可用'))
    expect(wrapper.get('[data-testid="audit-retry"]')).toBeTruthy()
    expect(wrapper.text()).not.toContain('林墨')

    await wrapper.get('[data-testid="audit-retry"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    expect(getAuditLogs).toHaveBeenCalledTimes(2)
  })
})

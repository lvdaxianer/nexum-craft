import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, expect, it, vi } from 'vitest'
import * as auditApi from '../api'
import AuditLogPage from './AuditLogPage.vue'

describe('AuditLogPage', () => {
  it('shows paginated audit entries and opens an entry detail', async () => {
    vi.spyOn(auditApi, 'getAuditLogs').mockResolvedValue({
      items: [{ id: 'audit-001', time: '2026-12-02 15:42:10', actor: '林墨', action: '创建工作区', target: 'workspace-1', scope: 'WORKSPACE', result: 'success', details: '创建完成', ip: 'trace-1' }],
      page: 1,
      pageSize: 5,
      total: 1,
      totalPages: 1,
    })
    vi.spyOn(auditApi, 'getAuditDetail').mockResolvedValue({ id: 'audit-001', time: '2026-12-02 15:42:10', actor: '林墨', action: '创建工作区', target: 'workspace-1', scope: 'WORKSPACE', result: 'success', details: '创建完成', ip: 'trace-1' })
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

    await wrapper.get('[data-audit-id="audit-001"]').trigger('click')
    expect(wrapper.text()).toContain('操作详情')
    expect(wrapper.text()).toContain('创建工作区')
  })

  it('shows a retryable API error instead of local seed entries', async () => {
    vi.spyOn(auditApi, 'getAuditLogs').mockRejectedValue(new Error('审计接口暂不可用'))
    const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/audit', component: AuditLogPage }] })
    await router.push('/audit')
    await router.isReady()

    const wrapper = mount(AuditLogPage, { global: { plugins: [createPinia(), router] } })

    await vi.waitFor(() => expect(wrapper.get('[role="alert"]').text()).toContain('审计接口暂不可用'))
    expect(wrapper.get('[data-testid="audit-retry"]')).toBeTruthy()
    expect(wrapper.text()).not.toContain('林墨')
  })
})

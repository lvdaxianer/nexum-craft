import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { getAuditLogs } from './api'

describe('audit API', () => {
  afterEach(() => {
    vi.restoreAllMocks()
  })

  it('sends the audit type and maps backend display fields without exposing codes', async () => {
    const get = vi.spyOn(apiClient, 'get').mockResolvedValue({
      items: [{
        id: 'audit-login-001',
        createdAt: '2026-12-16T09:10:11.000Z',
        auditType: 'LOGIN',
        actorName: '平台管理员',
        actorAccount: 'admin',
        actorUserId: null,
        action: 'LOGIN_SUCCESS',
        actionLabel: '登录成功',
        targetType: 'AUTH_SESSION',
        targetTypeLabel: '登录会话',
        targetId: 'session-001',
        targetName: '平台登录',
        result: 'SUCCESS',
        clientIp: '127.0.0.1',
        userAgent: 'Chrome',
        traceId: 'trace-login-001',
        details: '密码验证通过。',
      }],
      page: 1,
      pageSize: 20,
      total: 1,
      totalPages: 1,
    })

    const page = await getAuditLogs({ auditType: 'LOGIN', page: 1, pageSize: 20 })

    expect(get).toHaveBeenCalledWith('/audit/logs', { query: { keyword: undefined, result: undefined, type: 'LOGIN', page: 1, pageSize: 20 } })
    expect(page.items[0]).toMatchObject({
      auditType: 'LOGIN',
      actor: '平台管理员',
      actorAccount: 'admin',
      action: '登录成功',
      target: '平台登录',
      scope: '登录会话',
      ip: '127.0.0.1',
      traceId: 'trace-login-001',
      userAgent: 'Chrome',
    })
    expect(page.items[0].action).not.toBe('LOGIN_SUCCESS')
    expect(page.items[0].scope).not.toBe('AUTH_SESSION')
  })
})

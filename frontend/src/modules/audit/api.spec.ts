import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { formatAuditTimestamp, getAuditLogs } from './api'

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

  it('falls back to safe Chinese labels when historical fields are missing', async () => {
    vi.spyOn(apiClient, 'get').mockResolvedValue({
      items: [{
        id: 'audit-legacy-001',
        createdAt: '2026-12-16T09:10:11.000Z',
        auditType: null,
        actorName: null,
        actorAccount: null,
        actorUserId: null,
        action: null,
        actionLabel: null,
        targetType: 'UNKNOWN_TARGET',
        targetTypeLabel: null,
        targetId: null,
        targetName: null,
        result: null,
        clientIp: null,
        userAgent: null,
        traceId: null,
        details: null,
      }],
      page: 1,
      pageSize: 20,
      total: 1,
      totalPages: 1,
    })

    const page = await getAuditLogs({ auditType: 'OPERATION', page: 1, pageSize: 20 })

    expect(page.items[0]).toMatchObject({
      auditType: 'OPERATION',
      actor: '未知操作者',
      actorAccount: '未知账号',
      action: '其他操作',
      target: '平台',
      scope: '平台',
      result: 'failed',
      ip: '无 IP',
      userAgent: '未知客户端',
      traceId: '无 traceId',
      details: '无详情',
    })
    expect(page.items[0].target).not.toBe('UNKNOWN_TARGET')
  })

  it('formats nanosecond UTC timestamps to local YYYY-MM-DD HH:mm:ss', () => {
    const formatted = formatAuditTimestamp('2026-12-17T15:21:51.0805642Z')
    const date = new Date('2026-12-17T15:21:51.0805642Z')
    const pad = (num: number) => String(num).padStart(2, '0')
    const expected = `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`

    expect(formatted).toBe(expected)
    expect(formatted).toMatch(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}$/)
  })

  it('strips fractional seconds from timezone-less timestamps and handles empty input', () => {
    expect(formatAuditTimestamp('2026-12-16 09:10:11.123456')).toBe('2026-12-16 09:10:11')
    expect(formatAuditTimestamp('')).toBe('-')
  })
})

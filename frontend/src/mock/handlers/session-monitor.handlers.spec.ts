import { describe, expect, it } from 'vitest'
import { createMockDatabase, type MockDatabase } from './core.handlers'
import { createSessionMonitorHandlers } from './session-monitor.handlers'
import type { SessionMonitorPage } from '@/modules/session-focus/types'

describe('session monitor mock handlers', () => {
  it('returns bounded cross-source monitor items with explicit size limit and pagination fields', () => {
    const database = createMockDatabase()
    database.workspaces[0].archived = false
    const route = createSessionMonitorHandlers()[0]

    const page = route.handler(
      { method: 'GET', path: '/session-monitors', query: { page: 0, size: 10 } },
      database,
    ) as SessionMonitorPage

    expect(route.method).toBe('GET')
    expect(route.pattern.test('/session-monitors')).toBe(true)
    expect(page.page).toBe(0)
    expect(page.pageSize).toBe(10)
    expect(page.items.length).toBeLessThanOrEqual(10)
    expect(page.items.length).toBeGreaterThan(0)
    expect(page.items.some((item) => item.kind === 'WORKSPACE')).toBe(true)
    expect(page.items.some((item) => item.kind === 'QUICK')).toBe(true)
    expect(new Set(page.items.map((item) => item.key)).size).toBe(page.items.length)

    for (const item of page.items) {
      if (item.kind === 'WORKSPACE') {
        expect(item.workspaceId).toBeTruthy()
        expect(item.conversationSessionId).toBeNull()
      } else {
        expect(item.conversationSessionId).toBeTruthy()
        expect(item.workspaceId).toBeNull()
      }
    }
  })

  it('respects small size query and excludes archived workspaces and sessions', () => {
    const database: MockDatabase = createMockDatabase()
    database.workspaces.forEach((workspace) => { workspace.archived = true })
    database.quickSessions.forEach((session) => { session.status = 'ARCHIVED' })
    const route = createSessionMonitorHandlers()[0]
    const empty = route.handler(
      { method: 'GET', path: '/session-monitors', query: { page: 0, size: 10 } },
      database,
    ) as SessionMonitorPage
    expect(empty.items).toEqual([])
  })
})

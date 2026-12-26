import { describe, expect, it } from 'vitest'
import {
  formatFocusTarget,
  parseFocusTarget,
  targetFromMonitorItem,
  type SessionMonitorItem,
} from './types'

const WS_ID = '1a2b3c40-7777-4888-8999-000011112222'
const Q_ID = '9b7c9d10-1111-4222-8333-444455556666'

describe('session-focus target key helpers', () => {
  it('round-trips workspace and quick targets without touching drawer/editor params', () => {
    expect(formatFocusTarget({ kind: 'WORKSPACE', workspaceId: WS_ID, projectId: WS_ID })).toBe(`workspace:${WS_ID}`)
    expect(formatFocusTarget({ kind: 'QUICK', conversationSessionId: Q_ID })).toBe(`quick:${Q_ID}`)
    expect(parseFocusTarget(`workspace:${WS_ID}`)).toEqual({ kind: 'WORKSPACE', workspaceId: WS_ID })
    expect(parseFocusTarget(`quick:${Q_ID}`)).toEqual({ kind: 'QUICK', conversationSessionId: Q_ID })
  })

  it('accepts safe slug IDs from mock fixtures as well as UUIDs while rejecting unsafe path characters', () => {
    expect(parseFocusTarget('workspace:workspace-main')).toEqual({ kind: 'WORKSPACE', workspaceId: 'workspace-main' })
    expect(parseFocusTarget('quick:quick-session-123')).toEqual({ kind: 'QUICK', conversationSessionId: 'quick-session-123' })
    expect(parseFocusTarget('workspace:bad id')).toBeUndefined()
    expect(parseFocusTarget('workspace:a<b')).toBeUndefined()
  })

  it('rejects malformed or unsupported focusSession values safely', () => {
    expect(parseFocusTarget(null)).toBeUndefined()
    expect(parseFocusTarget('')).toBeUndefined()
    expect(parseFocusTarget('drawer:abc')).toBeUndefined()
    expect(parseFocusTarget('workspace:bad/id')).toBeUndefined()
    expect(parseFocusTarget('workspace:')).toBeUndefined()
    expect(parseFocusTarget(`workspace:${WS_ID}/extra`)).toBeUndefined()
    expect(parseFocusTarget(`quick:${Q_ID}?x=1`)).toBeUndefined()
  })

  it('derives target only from valid kind-specific identifiers and never mixes IDs', () => {
    const wsItem: SessionMonitorItem = {
      key: `workspace:${WS_ID}`, kind: 'WORKSPACE', projectId: Q_ID, workspaceId: WS_ID,
      conversationSessionId: Q_ID, title: '工作区', status: 'RUNNING', progressText: '运行中',
      pendingCount: 0, taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false,
    }
    expect(targetFromMonitorItem(wsItem)).toEqual({ kind: 'WORKSPACE', workspaceId: WS_ID, projectId: Q_ID })

    const quickItem: SessionMonitorItem = {
      ...wsItem, key: `quick:${Q_ID}`, kind: 'QUICK', workspaceId: null, projectId: null,
    }
    expect(targetFromMonitorItem(quickItem)).toEqual({ kind: 'QUICK', conversationSessionId: Q_ID })
    expect(targetFromMonitorItem({ ...wsItem, workspaceId: null })).toBeUndefined()
    expect(targetFromMonitorItem({ ...quickItem, conversationSessionId: null })).toBeUndefined()
  })
})

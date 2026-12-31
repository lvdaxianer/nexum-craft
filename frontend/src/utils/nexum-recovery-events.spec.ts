import { describe, expect, it } from 'vitest'
import type { NexumEvent } from 'nexum-ai/chat-surface'
import { createNexumRunRecoveryTracker, isNonFinalRecoveryEvent } from './nexum-recovery-events'

function event(type: string, runID = 'run-1', data: Record<string, unknown> = {}): NexumEvent {
  return {
    eventID: `${runID}-${type}-${JSON.stringify(data)}`,
    runID,
    sessionID: 'session-1',
    type: type as NexumEvent['type'],
    sequence: 1,
    occurredAt: '2026-12-31T00:00:00.000Z',
    data: data as NexumEvent['data'],
  } as NexumEvent
}

describe('nexum recovery event classification', () => {
  it('identifies non-final recovery events without misclassifying blocked failures or cancellation', () => {
    expect(isNonFinalRecoveryEvent(event('session.recovery.pending', 'run-1', { recovery: 'goal_supervisor' }))).toBe(true)
    expect(isNonFinalRecoveryEvent(event('run.settled', 'run-1', { result: 'recovery_waiting' }))).toBe(true)
    expect(isNonFinalRecoveryEvent(event('run.failed', 'run-1', { recovery: 'goal_mode' }))).toBe(true)
    expect(isNonFinalRecoveryEvent(event('run.timeout', 'run-1', { recovery: 'goal_mode' }))).toBe(true)

    expect(isNonFinalRecoveryEvent(event('run.failed', 'run-1', {
      recovery: 'goal_supervisor', reason: 'unrecoverable_failure',
    }))).toBe(false)
    expect(isNonFinalRecoveryEvent(event('session.failed', 'run-1', { recovery: 'goal_mode' }))).toBe(false)
    expect(isNonFinalRecoveryEvent(event('session.cancelled', 'run-1'))).toBe(false)
    expect(isNonFinalRecoveryEvent(event('run.settled', 'run-1', { result: 'completed' }))).toBe(false)
  })

  it('correlates untagged run.settled failure with preceding recovery signals for the same runID only', () => {
    const tracker = createNexumRunRecoveryTracker()
    expect(tracker.observe(event('run.failed', 'run-a', { recovery: 'goal_mode' }))).toBe(true)
    expect(tracker.observe(event('run.settled', 'run-b', { result: 'failed' }))).toBe(false)
    expect(tracker.observe(event('run.settled', 'run-a', { result: 'failed' }))).toBe(true)
    expect(tracker.observe(event('run.settled', 'run-a', { result: 'failed' }))).toBe(false)
  })

  it('clears pending recovery correlation when a new attempt starts or a real session terminal arrives', () => {
    const tracker = createNexumRunRecoveryTracker()
    tracker.observe(event('session.recovery.pending', 'run-a', { recovery: 'goal_mode' }))
    expect(tracker.observe(event('run.started', 'run-a'))).toBe(false)
    expect(tracker.observe(event('run.settled', 'run-a', { result: 'failed' }))).toBe(false)

    tracker.observe(event('session.recovery.pending', 'run-b', { recovery: 'goal_supervisor' }))
    expect(tracker.observe(event('session.cancelled', 'run-b'))).toBe(false)
    expect(tracker.observe(event('run.settled', 'run-b', { result: 'cancelled' }))).toBe(false)
  })
})

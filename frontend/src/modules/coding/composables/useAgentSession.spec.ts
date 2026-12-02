import { describe, expect, it, vi } from 'vitest'
import { useAgentSession } from './useAgentSession'

describe('useAgentSession', () => {
  it('moves a submitted prompt through queued, processing, and completed states', async () => {
    vi.useFakeTimers()
    const session = useAgentSession()

    const request = session.sendMessage('整理当前文件')
    expect(session.taskStatus.value).toBe('queued')

    await vi.advanceTimersByTimeAsync(600)
    await request

    expect(session.taskStatus.value).toBe('completed')
    expect(session.messages.value.at(-1)?.role).toBe('assistant')
    vi.useRealTimers()
  })

  it('keeps cancellation visible and prevents the task from completing', async () => {
    vi.useFakeTimers()
    const session = useAgentSession()

    const request = session.sendMessage('执行一项长任务')
    session.cancelTask()
    await vi.advanceTimersByTimeAsync(600)
    await request

    expect(session.taskStatus.value).toBe('cancelled')
    expect(session.statusMessage.value).toContain('已取消')
    vi.useRealTimers()
  })

  it('marks a running task as failed when the Agent connection drops', async () => {
    vi.useFakeTimers()
    const session = useAgentSession()

    const request = session.sendMessage('执行连接检查')
    await vi.advanceTimersByTimeAsync(140)
    session.disconnect()
    await vi.advanceTimersByTimeAsync(500)
    await request

    expect(session.connectionStatus.value).toBe('disconnected')
    expect(session.taskStatus.value).toBe('failed')
    expect(session.statusMessage.value).toContain('重连')
    vi.useRealTimers()
  })
})

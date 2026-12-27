import { describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { createSessionRuntime, createSessionRuntimeAdapter, type SessionRuntimeTarget } from './session-runtime'

function createAdapter(): ChatProtocolAdapter {
  return {
    loadHistory: vi.fn(),
    loadState: vi.fn(),
    subscribeEvents: vi.fn(),
    listSkills: vi.fn(),
    sendMessage: vi.fn(),
    replyPermission: vi.fn(),
    replyQuestion: vi.fn(),
    cancelQuestion: vi.fn(),
    cancelRun: vi.fn(),
    continueRun: vi.fn(),
  } as unknown as ChatProtocolAdapter
}

function createTarget(key: string, sessionId: string, adapter = createAdapter()): SessionRuntimeTarget {
  return { key, sessionId, adapter, title: key, readOnly: false }
}

describe('session runtime', () => {
  it('keeps only the newest target active', () => {
    const runtime = createSessionRuntime()
    runtime.activate(createTarget('quick:q1', 'runtime-1'))
    runtime.activate(createTarget('workspace:w2', 'runtime-2'))

    expect(runtime.activeTarget.value?.key).toBe('workspace:w2')
    expect(runtime.activeTarget.value?.sessionId).toBe('runtime-2')
  })

  it('invalidates callbacks from a previous target', () => {
    const runtime = createSessionRuntime()
    const first = runtime.activate(createTarget('quick:q1', 'runtime-1'))
    runtime.activate(createTarget('quick:q2', 'runtime-2'))

    expect(runtime.isCurrent(first)).toBe(false)
  })

  it('releases the active target without cancelling the backend task', () => {
    const adapter = createAdapter()
    const runtime = createSessionRuntime()
    runtime.activate(createTarget('quick:q1', 'runtime-1', adapter))

    runtime.deactivate()

    expect(runtime.activeTarget.value).toBeNull()
    expect(adapter.cancelRun).not.toHaveBeenCalled()
  })

  it('forwards proxy calls to the current adapter after a target switch', async () => {
    const firstAdapter = createAdapter()
    const secondAdapter = createAdapter()
    const runtime = createSessionRuntime()
    const proxy = createSessionRuntimeAdapter(runtime)

    runtime.activate(createTarget('quick:q1', 'runtime-1', firstAdapter))
    await proxy.sendMessage({ sessionID: 'runtime-1', parts: [{ type: 'text', text: 'first' }] } as never)
    runtime.activate(createTarget('quick:q2', 'runtime-2', secondAdapter))
    await proxy.sendMessage({ sessionID: 'runtime-2', parts: [{ type: 'text', text: 'second' }] } as never)

    expect(firstAdapter.sendMessage).toHaveBeenCalledTimes(1)
    expect(secondAdapter.sendMessage).toHaveBeenCalledTimes(1)
  })

  it('rejects required proxy calls while inactive', async () => {
    const runtime = createSessionRuntime()
    const proxy = createSessionRuntimeAdapter(runtime)

    await expect(proxy.sendMessage({ sessionID: 'runtime-1', parts: [] } as never)).rejects.toThrow('聊天运行时未激活')
  })
})

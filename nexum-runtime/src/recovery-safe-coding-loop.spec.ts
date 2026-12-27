import { describe, expect, test } from "bun:test"
import type {
  MessageStore,
  NexumCodingLoop,
  NexumExecutionRecord,
  NexumExecutionStore,
  NexumSessionService,
} from "nexum-ai/core"
import { hasPendingToolCalls, withPendingToolRecovery } from "./recovery-safe-coding-loop"

describe("pending tool recovery", () => {
  test("recognizes an assistant message with an unfinished tool call", () => {
    expect(hasPendingToolCalls({
      role: "assistant",
      content: "",
      toolCalls: [{ id: "call-1", name: "shell", input: { command: "sleep 7200" } }],
    })).toBe(true)
    expect(hasPendingToolCalls({ role: "assistant", content: "done" })).toBe(false)
  })

  test("continues a pending tool call with the same execution id", async () => {
    const record = executionRecord({ status: "recovery_waiting" })
    const calls: Array<{ sessionID: string; context?: Record<string, unknown> }> = []
    const settled: Array<{ id: string; status: string; errorCode?: string }> = []
    const executionStore = fakeExecutionStore(record, settled)
    const loop = fakeLoop(calls)
    const wrapped = withPendingToolRecovery(loop, {
      messageStore: fakeMessageStore([{
        role: "assistant",
        content: "仍在执行",
        toolCalls: [{ id: "call-1", name: "shell", input: { command: "sleep 7200" } }],
      }]),
      executionStore,
      sessions: fakeSessions(),
    })

    await wrapped.recover?.()

    expect(calls).toEqual([{
      sessionID: record.sessionID,
      context: expect.objectContaining({
        executionID: record.executionID,
        continuationHint: expect.stringContaining("未完成的工具调用"),
        modelBindings: record.modelBindings,
      }),
    }])
    expect(settled).toEqual([])
  })

  test("keeps a genuinely non-continuable execution waiting", async () => {
    const record = executionRecord({ status: "running" })
    const settled: Array<{ id: string; status: string; errorCode?: string }> = []
    const wrapped = withPendingToolRecovery(fakeLoop([]), {
      messageStore: fakeMessageStore([{ role: "assistant", content: "没有工具调用" }]),
      executionStore: fakeExecutionStore(record, settled),
      sessions: fakeSessions(),
    })

    await wrapped.recover?.()

    expect(settled).toEqual([{
      id: record.executionID,
      status: "recovery_waiting",
      errorCode: "not_continuable",
    }])
  })
})

function executionRecord(overrides: Partial<NexumExecutionRecord>): NexumExecutionRecord {
  return {
    executionID: "execution-1",
    sessionID: "session-1",
    mode: "prompt",
    status: "recovery_waiting",
    attempt: 1,
    maxAttempts: 3,
    recoverable: true,
    createdAt: new Date().toISOString(),
    updatedAt: new Date().toISOString(),
    modelBindings: { llm: { modelID: "model-1" } } as NexumExecutionRecord["modelBindings"],
    ...overrides,
  }
}

function fakeMessageStore(messages: readonly unknown[]): MessageStore {
  return {
    load: async () => messages as never,
    save: async () => {},
    delete: async () => {},
  }
}

function fakeSessions(): NexumSessionService {
  return {
    get: async () => ({ status: "running" } as never),
  } as unknown as NexumSessionService
}

function fakeExecutionStore(
  record: NexumExecutionRecord,
  settled: Array<{ id: string; status: string; errorCode?: string }>,
): NexumExecutionStore {
  return {
    list: async () => [record],
    get: async () => record,
    claim: async () => record,
    settle: async (id, status, errorCode) => {
      settled.push({ id, status, errorCode })
      return { ...record, status, errorCode }
    },
    deleteSession: async () => {},
  }
}

function fakeLoop(calls: Array<{ sessionID: string; context?: Record<string, unknown> }>): NexumCodingLoop {
  return {
    run: async () => ({}) as never,
    cancel: async () => ({}) as never,
    continueStart: async (sessionID, context) => {
      calls.push({ sessionID, context: context as Record<string, unknown> })
      return {
        accepted: true,
        admission: Promise.resolve({}) as never,
        promise: Promise.resolve({}) as never,
      }
    },
    recover: async () => [],
  }
}

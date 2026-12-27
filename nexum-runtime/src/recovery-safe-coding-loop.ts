import type {
  MessageStore,
  ModelMessage,
  NexumCodingLoop,
  NexumExecutionRecord,
  NexumExecutionStore,
  NexumSessionService,
} from "nexum-ai/core"

const PENDING_TOOL_RECOVERY_HINT = "继续执行上一条未完成的工具调用，并完成当前任务。"

type RecoveryDependencies = {
  messageStore: MessageStore
  executionStore: NexumExecutionStore
  sessions: NexumSessionService
}

/**
 * Assistant 工具调用已经落盘、但工具结果尚未落盘时，进程重启后仍可恢复。
 *
 * Nexum 1.3.1 的默认恢复判断只接受 user/tool 结尾消息，
 * 因而会把“assistant + pending toolCalls”错误地结算为 not_continuable。
 * 这里保留同一 executionID，通过 continueStart 重新进入 loop，避免长任务因
 * SSE/进程切换而被永久卡在 recovery_waiting。
 */
export function withPendingToolRecovery(
  loop: NexumCodingLoop,
  dependencies: RecoveryDependencies,
): NexumCodingLoop {
  if (!loop.recover || !loop.continueStart) return loop

  return {
    ...loop,
    recover: () => recoverPendingExecutions(loop, dependencies),
  }
}

export function hasPendingToolCalls(message: ModelMessage | undefined): boolean {
  return message?.role === "assistant" && (message.toolCalls?.length ?? 0) > 0
}

async function recoverPendingExecutions(
  loop: NexumCodingLoop,
  dependencies: RecoveryDependencies,
): Promise<readonly NexumExecutionRecord[]> {
  const records = await dependencies.executionStore.list()
  const stale = records.filter((record) => record.status === "running" || record.status === "recovery_waiting")

  return Promise.all(stale.map((record) => recoverExecution(loop, dependencies, record)))
}

async function recoverExecution(
  loop: NexumCodingLoop,
  dependencies: RecoveryDependencies,
  record: NexumExecutionRecord,
): Promise<NexumExecutionRecord> {
  const session = await dependencies.sessions.get(record.sessionID)
  if (!session) {
    return dependencies.executionStore.settle(record.executionID, "recovery_waiting", "session_not_found")
  }
  if (session.status === "cancelled" || session.status === "failed") {
    return dependencies.executionStore.settle(record.executionID, "cancelled")
  }
  if (record.attempt >= record.maxAttempts) {
    return dependencies.executionStore.settle(record.executionID, "recovery_exhausted", "attempt_limit")
  }

  const history = await dependencies.messageStore.load(record.sessionID)
  const lastMessage = history.at(-1)
  const pendingToolCall = hasPendingToolCalls(lastMessage)
  const hasNormalContinuation =
    (lastMessage?.role === "user" || lastMessage?.role === "tool") && lastMessage.content.trim().length > 0

  if (!pendingToolCall && !hasNormalContinuation) {
    return dependencies.executionStore.settle(record.executionID, "recovery_waiting", "not_continuable")
  }

  const context = {
    executionID: record.executionID,
    ...(record.modelBindings ? { modelBindings: record.modelBindings } : {}),
    ...(pendingToolCall ? { continuationHint: PENDING_TOOL_RECOVERY_HINT } : {}),
  } as Parameters<NonNullable<NexumCodingLoop["continueStart"]>>[1]
  const started = await loop.continueStart!(record.sessionID, context)
  if (!started.accepted) {
    return (await dependencies.executionStore.get(record.executionID)) ?? record
  }

  started.promise.catch(() => {
    // The execution store and event journal are the durable failure record.
  })
  return (await dependencies.executionStore.get(record.executionID)) ?? record
}

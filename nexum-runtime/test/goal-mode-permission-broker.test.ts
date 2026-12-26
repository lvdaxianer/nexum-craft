import { describe, expect, test } from "bun:test"
import {
  NexumPermissionError,
  type NexumPermissionBroker,
  type NexumPermissionDecision,
  type NexumPermissionPolicyRule,
  type NexumPermissionPolicyStore,
  type NexumPermissionReply,
  type NexumPermissionRequest,
  type PermissionEffect,
  type SessionRecord,
  type SessionStore,
  type ToolRequest,
} from "nexum-ai/core"
import { createGoalModePermissionBroker } from "../src/goal-mode-permission-broker"

type PolicyStoreState = {
  rules: NexumPermissionPolicyRule[]
}

/**
 * 创建只读测试权限策略 Store。
 *
 * @param state 测试策略状态
 * @returns 权限策略 Store
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createPolicyStore(state: PolicyStoreState): NexumPermissionPolicyStore {
  return {
    list: async () => state.rules,
    get: async (ruleID) => state.rules.find((rule) => rule.id === ruleID),
    add: async () => { throw new Error("unexpected add") },
    update: async () => { throw new Error("unexpected update") },
    remove: async () => { throw new Error("unexpected remove") },
  }
}

/**
 * 创建按 Session ID 开启目标模式的测试 Session Store。
 *
 * @param goalModeSessionIDs 目标模式 Session ID 列表
 * @returns Session Store
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createSessionStore(goalModeSessionIDs: readonly string[]): SessionStore {
  return {
    list: async () => [],
    get: async (sessionID) => goalModeSessionIDs.includes(sessionID)
      ? { sessionID, goalMode: true } as SessionRecord
      : undefined,
    save: async () => {},
    delete: async () => {},
  }
}

/**
 * 创建可记录调用次数的测试回退 Broker。
 *
 * @param effect 回退 Broker 返回的权限效果
 * @returns 带调用计数的权限 Broker
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createFallbackBroker(effect: PermissionEffect): NexumPermissionBroker & { calls: number } {
  const broker = {
    calls: 0,
    policy: createPolicyStore({ rules: [] }),
    evaluate: async (_request: ToolRequest) => {
      broker.calls += 1
      return effect
    },
    list: async () => [],
    reply: async () => "allow_once" as const,
    cancel: async () => {},
  }
  return broker
}

type PendingBrokerStub = NexumPermissionBroker & {
  readonly replies: NexumPermissionReply[]
}

/**
 * 创建带 pending 请求列表与回复记录的回退 Broker。
 *
 * @param pending 初始待审批请求
 * @param failures 按请求 ID 模拟回复失败的错误
 * @returns 可观测回复序列的 Broker
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createPendingBroker(
  pending: readonly NexumPermissionRequest[],
  failures: ReadonlyMap<string, Error> = new Map(),
): PendingBrokerStub {
  const replies: NexumPermissionReply[] = []
  const remaining = [...pending]
  return {
    replies,
    policy: createPolicyStore({ rules: [] }),
    evaluate: async () => "ask",
    list: async (sessionID: string) => remaining.filter((item) => item.sessionID === sessionID),
    reply: async (input: NexumPermissionReply): Promise<NexumPermissionDecision> => {
      const failure = failures.get(input.requestID)
      // 模拟指定请求回复时的领域或存储异常
      if (failure) throw failure
      replies.push(input)
      const index = remaining.findIndex((item) => item.id === input.requestID)
      if (index >= 0) remaining.splice(index, 1)
      return input.decision
    },
    cancel: async () => {},
  }
}

/**
 * 创建待审批权限请求。
 *
 * @param id 请求 ID
 * @param resource 目标资源
 * @returns 待审批权限请求
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function pendingRequest(id: string, resource: string): NexumPermissionRequest {
  return {
    id,
    sessionID: "goal-session",
    action: "read",
    resource,
    requiresExplicitConsent: true,
  }
}

/**
 * 创建匹配工作空间外资源的明确拒绝策略。
 *
 * @returns 明确拒绝策略
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function denyRule(): NexumPermissionPolicyRule {
  const timestamp = "2026-12-26T00:00:00.000Z"
  return {
    id: "deny-outside",
    action: "*",
    resource: "/outside/notes.md",
    effect: "deny",
    scope: "global",
    createdAt: timestamp,
    updatedAt: timestamp,
  }
}

/**
 * 创建测试工具请求。
 *
 * @param sessionID Runtime Session ID
 * @param requiresExplicitConsent 是否需要工作空间外明确授权
 * @returns 工具请求
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function request(sessionID: string, requiresExplicitConsent = false): ToolRequest {
  return {
    sessionID,
    toolName: "filesystem_read",
    action: "read",
    resource: requiresExplicitConsent ? "/outside/notes.md" : "src/notes.md",
    requiresExplicitConsent,
    input: {},
  }
}

describe("goal-mode permission broker", () => {
  test("allows ordinary requests in goal mode without delegating", async () => {
    const fallback = createFallbackBroker("ask")
    const broker = createGoalModePermissionBroker({
      policyStore: createPolicyStore({ rules: [] }),
      sessionStore: createSessionStore(["goal-session"]),
      fallbackBroker: fallback,
    })

    await expect(broker.evaluate(request("goal-session"))).resolves.toBe("allow")
    expect(fallback.calls).toBe(0)
  })

  test("allows workspace-external requests in goal mode", async () => {
    const broker = createGoalModePermissionBroker({
      policyStore: createPolicyStore({ rules: [] }),
      sessionStore: createSessionStore(["goal-session"]),
      fallbackBroker: createFallbackBroker("ask"),
    })

    await expect(broker.evaluate(request("goal-session", true))).resolves.toBe("allow")
  })

  test("keeps an explicit deny ahead of goal mode", async () => {
    const broker = createGoalModePermissionBroker({
      policyStore: createPolicyStore({ rules: [denyRule()] }),
      sessionStore: createSessionStore(["goal-session"]),
      fallbackBroker: createFallbackBroker("allow"),
    })

    await expect(broker.evaluate(request("goal-session", true))).resolves.toBe("deny")
  })

  test("delegates non-goal and missing sessions to the existing broker", async () => {
    const fallback = createFallbackBroker("ask")
    const broker = createGoalModePermissionBroker({
      policyStore: createPolicyStore({ rules: [] }),
      sessionStore: createSessionStore(["goal-session"]),
      fallbackBroker: fallback,
    })

    await expect(broker.evaluate(request("normal-session"))).resolves.toBe("ask")
    await expect(broker.evaluate(request("missing-session", true))).resolves.toBe("ask")
    expect(fallback.calls).toBe(2)
  })
})

describe("goal-mode permission broker activateGoalMode", () => {
  test("settles explicit deny as deny and others as allow_once on activation", async () => {
    const fallback = createPendingBroker([
      pendingRequest("p1", "/outside/notes.md"),
      pendingRequest("p2", "/workspace/src/index.ts"),
    ])
    const broker = createGoalModePermissionBroker({
      policyStore: createPolicyStore({ rules: [denyRule()] }),
      sessionStore: createSessionStore(["goal-session"]),
      fallbackBroker: fallback,
    })

    await expect(broker.activateGoalMode?.("goal-session")).resolves.toBeUndefined()
    expect(fallback.replies).toEqual([
      { sessionID: "goal-session", requestID: "p1", decision: "deny" },
      { sessionID: "goal-session", requestID: "p2", decision: "allow_once" },
    ])
  })

  test("ignores concurrent not_found replies while failing other errors", async () => {
    const concurrent = new Map<string, Error>([
      ["p1", new NexumPermissionError("not_found", "already settled")],
    ])
    const tolerant = createPendingBroker([pendingRequest("p1", "a.md"), pendingRequest("p2", "b.md")], concurrent)
    const tolerantBroker = createGoalModePermissionBroker({
      policyStore: createPolicyStore({ rules: [] }),
      sessionStore: createSessionStore(["goal-session"]),
      fallbackBroker: tolerant,
    })

    await expect(tolerantBroker.activateGoalMode?.("goal-session")).resolves.toBeUndefined()
    expect(tolerant.replies).toEqual([
      { sessionID: "goal-session", requestID: "p2", decision: "allow_once" },
    ])

    const broken = createPendingBroker(
      [pendingRequest("p3", "c.md")],
      new Map([["p3", new Error("storage unavailable")]]),
    )
    const brokenBroker = createGoalModePermissionBroker({
      policyStore: createPolicyStore({ rules: [] }),
      sessionStore: createSessionStore(["goal-session"]),
      fallbackBroker: broken,
    })
    await expect(brokenBroker.activateGoalMode?.("goal-session")).rejects.toThrow("storage unavailable")
  })
})

import { describe, expect, test } from "bun:test"
import type {
  NexumPermissionBroker,
  NexumPermissionPolicyRule,
  NexumPermissionPolicyStore,
  PermissionEffect,
  SessionRecord,
  SessionStore,
  ToolRequest,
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

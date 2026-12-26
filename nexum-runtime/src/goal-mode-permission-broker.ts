import {
  createNexumPermissionBroker,
  evaluateNexumPermissionPolicy,
  type NexumInteractionStore,
  type NexumPermissionBroker,
  type NexumPermissionPolicyStore,
  type PermissionEffect,
  type SessionStore,
  type ToolRequest,
} from "nexum-ai/core"

/** 目标模式权限 Broker 的依赖。 */
export type GoalModePermissionBrokerOptions = {
  readonly policyStore: NexumPermissionPolicyStore
  readonly sessionStore: Pick<SessionStore, "get">
  readonly interactionStore?: NexumInteractionStore
  readonly fallbackBroker?: NexumPermissionBroker
}

/**
 * 创建目标模式感知的权限 Broker。
 *
 * 目标模式在明确拒绝策略之后自动放行所有权限请求，其他请求委托给 Core Broker。
 *
 * @param options Broker 依赖
 * @returns 目标模式感知的权限 Broker
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createGoalModePermissionBroker(
  options: GoalModePermissionBrokerOptions,
): NexumPermissionBroker {
  const fallbackBroker = options.fallbackBroker ?? createNexumPermissionBroker({
    policyStore: options.policyStore,
    interactionStore: options.interactionStore,
  })
  return {
    ...fallbackBroker,
    evaluate: (request) => evaluateGoalModeRequest(request, options, fallbackBroker),
  }
}

/**
 * 选择单次工具请求的权限效果。
 *
 * @param request 工具请求
 * @param options Broker 依赖
 * @param fallbackBroker 非目标模式权限 Broker
 * @returns 权限效果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function evaluateGoalModeRequest(
  request: ToolRequest,
  options: GoalModePermissionBrokerOptions,
  fallbackBroker: NexumPermissionBroker,
): Promise<PermissionEffect> {
  const session = await options.sessionStore.get(request.sessionID)
  // 缺失或关闭目标模式时回到现有交互流程。
  if (session?.goalMode !== true) return fallbackBroker.evaluate(request)
  const policyDecision = evaluateNexumPermissionPolicy(request, await options.policyStore.list())
  // 明确拒绝必须优先于目标模式自动放行。
  if (policyDecision.effect === "deny") return "deny"
  return "allow"
}

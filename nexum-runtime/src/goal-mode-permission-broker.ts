import {
  createNexumPermissionBroker,
  evaluateNexumPermissionPolicy,
  NexumPermissionError,
  type NexumInteractionStore,
  type NexumPermissionBroker,
  type NexumPermissionPolicyRule,
  type NexumPermissionPolicyStore,
  type NexumPermissionRequest,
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
 * 目标模式在明确拒绝策略之后自动放行所有权限请求，其他请求委托给 Core Broker；
 * 激活目标模式结算存量 pending 请求时同样保留明确拒绝策略。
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
    activateGoalMode: (sessionID) => activateGoalMode(sessionID, options, fallbackBroker),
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

/**
 * 按策略结算目标模式激活时已有的待审批请求。
 *
 * @param sessionID 目标 Session ID
 * @param options Broker 依赖
 * @param fallbackBroker 负责 pending 状态与持久化的底层 Broker
 * @returns 全部请求结算完成的 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function activateGoalMode(
  sessionID: string,
  options: GoalModePermissionBrokerOptions,
  fallbackBroker: NexumPermissionBroker,
): Promise<void> {
  const pending = await fallbackBroker.list(sessionID)
  const rules = await options.policyStore.list()
  await Promise.all(pending.map((item) => settlePendingRequest(item, rules, fallbackBroker)))
}

/**
 * 回复单条 pending 请求并容忍并发已结算冲突。
 *
 * @param item 待审批权限请求
 * @param rules 权限策略快照
 * @param fallbackBroker 底层权限 Broker
 * @returns 回复完成的 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function settlePendingRequest(
  item: NexumPermissionRequest,
  rules: readonly NexumPermissionPolicyRule[],
  fallbackBroker: NexumPermissionBroker,
): Promise<void> {
  const decision = pendingDecision(item, rules)
  try {
    await fallbackBroker.reply({ sessionID: item.sessionID, requestID: item.id, decision })
  } catch (error) {
    // 并发已被用户或其他流程结算时按幂等成功处理，其余异常继续抛出
    if (isAlreadySettledError(error)) return
    throw error
  }
}

/**
 * 根据显式拒绝策略选择 pending 请求的回复决策。
 *
 * @param item 待审批权限请求
 * @param rules 权限策略规则列表
 * @returns 权限回复决策
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function pendingDecision(
  item: NexumPermissionRequest,
  rules: readonly NexumPermissionPolicyRule[],
): "deny" | "allow_once" {
  const effect = evaluateNexumPermissionPolicy(toToolRequest(item), rules).effect
  // 明确拒绝优先于目标模式一次性放行
  if (effect === "deny") return "deny"
  return "allow_once"
}

/**
 * 将 pending 展示结构还原为策略匹配所需的最小工具请求字段。
 *
 * @param item 待审批权限请求
 * @returns 策略评估输入
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function toToolRequest(item: NexumPermissionRequest): ToolRequest {
  return {
    sessionID: item.sessionID,
    toolName: item.action,
    action: item.action,
    resource: item.resource,
    ...(item.space ? { space: item.space } : {}),
    ...(item.requiresExplicitConsent !== undefined
      ? { requiresExplicitConsent: item.requiresExplicitConsent }
      : {}),
    input: {},
  }
}

/**
 * 判断异常是否为请求已不存在的并发结算错误。
 *
 * @param error 捕获的未知异常
 * @returns 属于权限请求 not_found 时为 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isAlreadySettledError(error: unknown): boolean {
  return error instanceof NexumPermissionError && error.code === "not_found"
}

import type { NexumEvent } from 'nexum-ai/chat-surface'

/** 恢复跟踪器可识别的事件类型常量，避免分支内散落魔法字符串。 */
const RECOVERY_EVENT_TYPE = {
  RUN_STARTED: 'run.started',
  RUN_SETTLED: 'run.settled',
  RUN_FAILED: 'run.failed',
  RUN_TIMEOUT: 'run.timeout',
  SESSION_RECOVERY_PENDING: 'session.recovery.pending',
} as const

/** 上游标记目标模式异常自恢复的 recovery 字段值。 */
const GOAL_MODE_RECOVERY = 'goal_mode'

/** 上游延期结算时写入 run.settled.data.result 的非终态值。 */
const RUN_RESULT_RECOVERY_WAITING = 'recovery_waiting'

/** 触发瞬态失败判定的失败事件类型集合（run.failed / run.timeout）。 */
const GOAL_MODE_FAILURE_TYPES: ReadonlySet<string> = new Set([
  RECOVERY_EVENT_TYPE.RUN_FAILED,
  RECOVERY_EVENT_TYPE.RUN_TIMEOUT,
])

/** 无论是否存在未完成恢复标记都应清除标记的真实 Session 终态事件。 */
const SESSION_TERMINAL_EVENT_TYPES: ReadonlySet<string> = new Set([
  'session.completed',
  'session.failed',
  'session.cancelled',
])

/** 按订阅流隔离的非最终恢复跟踪器。 */
export interface NexumRunRecoveryTracker {
  /**
   * 记录一条事件并判断它是否属于非最终恢复过程（不应按终态处理或消费）。
   *
   * @param event - Runtime 会话事件
   * @returns 处于自动恢复/等待恢复阶段时为 true
   * @author lvdaxianer@yeah.net
   * @date 2026-12-31
   */
  observe: (event: NexumEvent) => boolean
}

/**
 * 将未知事件 data 收窄为普通字符串键字典。
 *
 * @param event - Runtime 会话事件
 * @returns 非数组对象字典（缺失或为数组时返回空对象）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
function eventData(event: NexumEvent): Record<string, unknown> {
  // 协议 data 正常为对象；异常帧为数组或 null 时按空字典降级，避免读取属性抛错
  return typeof event.data === 'object' && event.data !== null && !Array.isArray(event.data)
    ? event.data as Record<string, unknown>
    : {}
}

/**
 * 判断单条事件自身是否明确表达非最终的运行恢复状态。
 *
 * 目标监督器续跑会发送 session.recovery.pending 与 result=recovery_waiting 的 run.settled；
 * goal_mode 异常自恢复会先发送带 recovery="goal_mode" 的 run.failed/run.timeout。
 * 不可恢复的 goal_supervisor 失败（reason=unrecoverable_failure）不属于瞬态恢复。
 *
 * @param event - Runtime 会话事件
 * @returns 明确为非最终恢复事件时为 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function isNonFinalRecoveryEvent(event: NexumEvent): boolean {
  const type: string = event.type
  const data = eventData(event)
  // 恢复待处理事件本身只代表进入恢复窗口，不表示运行已失败或完成
  if (type === RECOVERY_EVENT_TYPE.SESSION_RECOVERY_PENDING) return true
  // 延期结算只有 recovery_waiting 或 goal_mode 恢复结算属于非最终状态
  if (type === RECOVERY_EVENT_TYPE.RUN_SETTLED) {
    return data.result === RUN_RESULT_RECOVERY_WAITING || data.recovery === GOAL_MODE_RECOVERY
  }
  // 其余类型仅 goal_mode 的 run.failed / run.timeout 是自动重试前的瞬态失败
  return GOAL_MODE_FAILURE_TYPES.has(type) && data.recovery === GOAL_MODE_RECOVERY
}

/**
 * 为非最终恢复事件维护 runID 标记并返回 true。
 *
 * @param pendingRunIDs - 当前流内处于恢复窗口的 runID 集合
 * @param event - 已确认为非最终恢复的事件
 * @returns 固定返回 true，供调用方直接返回
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
function trackNonFinalRecovery(pendingRunIDs: Set<string>, event: NexumEvent): boolean {
  // run.settled 是本轮恢复信号序列的最后一条，消费后移除标记；其余恢复信号写入标记
  if (event.type === RECOVERY_EVENT_TYPE.RUN_SETTLED) {
    pendingRunIDs.delete(event.runID)
  } else {
    pendingRunIDs.add(event.runID)
  }
  return true
}

/**
 * 创建按订阅流隔离的恢复跟踪器。
 *
 * 上游 goal_mode 恢复序列最后的 run.settled 不重复携带 recovery 字段，
 * 需要用同一 runID 之前出现的恢复信号把它与真正失败区分开；下一轮 run.started 会重置该标记。
 *
 * @returns 有状态的逐事件观察器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function createNexumRunRecoveryTracker(): NexumRunRecoveryTracker {
  const pendingRunIDs = new Set<string>()

  return {
    observe(event) {
      const type: string = event.type
      // 新一轮 run.started 或真实 Session 终态到达时，旧恢复关联立即失效
      if (type === RECOVERY_EVENT_TYPE.RUN_STARTED || SESSION_TERMINAL_EVENT_TYPES.has(type)) {
        pendingRunIDs.delete(event.runID)
        return false
      }
      // 事件自身携带恢复语义时维护标记并按非终态处理
      if (isNonFinalRecoveryEvent(event)) return trackNonFinalRecovery(pendingRunIDs, event)
      // 仅未带 recovery 字段的 run.settled 需要消费同一 runID 的存量恢复标记；Set.delete 同时返回是否命中
      return type === RECOVERY_EVENT_TYPE.RUN_SETTLED && pendingRunIDs.delete(event.runID)
    },
  }
}

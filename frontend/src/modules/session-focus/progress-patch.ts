import type { NexumEvent } from 'nexum-ai/chat-surface'
import { translate } from '@/i18n'
import { isNonFinalRecoveryEvent } from '@/utils/nexum-recovery-events'
import { MONITOR_STATUS } from './constants'
import type { SessionMonitorStatus } from './types'

/** 小卡片可局部合并的状态/进展补丁字段。 */
export interface ProgressRowPatch {
  status?: SessionMonitorStatus
  progressText?: string
  pendingCount?: number
  stale?: boolean
}

type PatchHandler = (data: Record<string, unknown>) => ProgressRowPatch

/** 真实运行终态事件集合；非最终恢复事件在映射前单独拦截。 */
export const TERMINAL_EVENT_TYPES: ReadonlySet<string> = new Set([
  'run.settled', 'run.completed', 'run.failed', 'run.cancelled', 'run.timeout',
  'session.completed', 'session.failed', 'session.cancelled',
])

/** 需要触发一次服务端快照对账的事件类型集合（含目标监督恢复待处理信号）。 */
export const SNAPSHOT_TRIGGER_TYPES: ReadonlySet<string> = new Set([
  ...TERMINAL_EVENT_TYPES, 'session.recovery.pending',
  'permission.requested', 'question.request', 'question.result', 'question.cancelled',
])

/** run.settled.data.result 到监控状态的映射。 */
const RESULT_STATUS_MAP: Record<string, SessionMonitorStatus> = {
  completed: MONITOR_STATUS.COMPLETED,
  failed: MONITOR_STATUS.FAILED,
  cancelled: MONITOR_STATUS.CANCELLED,
}

/** run.settled.data.result 到进展文案 i18n 键的映射。 */
const RESULT_TEXT_KEY_MAP: Record<string, string> = {
  completed: 'sessionFocus.progressCompleted',
  failed: 'sessionFocus.progressFailed',
  cancelled: 'sessionFocus.progressCancelled',
}

/**
 * 构造自动恢复中的运行中补丁。
 *
 * @returns 状态为 RUNNING 且文案说明正在恢复的补丁
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function buildRecoveryProgressPatch(): ProgressRowPatch {
  return { status: MONITOR_STATUS.RUNNING, progressText: translate('sessionFocus.progressRecovering'), stale: false }
}

/**
 * 将单条 Runtime 事件映射为小卡片可展示的状态与进展文本补丁。
 *
 * @param event - Runtime 会话事件
 * @returns 状态/进展补丁（不需要改变展示的噪音事件返回 null）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function mapProgressEventToPatch(event: NexumEvent): ProgressRowPatch | null {
  // 1.4.0 的恢复信号优先于普通终态映射，避免 recovery_waiting 落入 completed 默认值
  if (isNonFinalRecoveryEvent(event)) return buildRecoveryProgressPatch()
  const handler = EVENT_PATCH_HANDLERS.get(event.type)
  // 噪音事件没有对应映射策略时保持卡片原样
  if (!handler) return null
  return handler(asDataRecord(event.data))
}

/**
 * 生成固定状态与文案的映射函数。
 *
 * @param status - 目标监控状态
 * @param textKey - 进展文案 i18n 键
 * @returns 事件数据无关的补丁构造函数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function statusHandler(status: SessionMonitorStatus, textKey: string): PatchHandler {
  return () => ({ status, progressText: translate(textKey), stale: false })
}

/** 事件类型到补丁映射函数的策略表（替代多重 if 相等判断）。 */
const EVENT_PATCH_HANDLERS = new Map<string, PatchHandler>([
  ['tool.request', (data) => ({
    status: MONITOR_STATUS.RUNNING,
    progressText: translate('sessionFocus.progressTool', {
      tool: stringField(data, 'toolName') || stringField(data, 'action') || translate('sessionFocus.toolFallback'),
    }),
    stale: false,
  })],
  ['run.started', statusHandler(MONITOR_STATUS.RUNNING, 'sessionFocus.progressStarted')],
  ['run.settled', (data) => {
    const result = stringField(data, 'result')
    const status = RESULT_STATUS_MAP[result] ?? MONITOR_STATUS.COMPLETED
    return { status, progressText: translate(RESULT_TEXT_KEY_MAP[result] ?? 'sessionFocus.progressCompleted'), stale: false }
  }],
  ['run.completed', statusHandler(MONITOR_STATUS.COMPLETED, 'sessionFocus.progressCompleted')],
  ['session.completed', statusHandler(MONITOR_STATUS.COMPLETED, 'sessionFocus.progressCompleted')],
  ['run.failed', statusHandler(MONITOR_STATUS.FAILED, 'sessionFocus.progressFailed')],
  ['session.failed', statusHandler(MONITOR_STATUS.FAILED, 'sessionFocus.progressFailed')],
  ['run.timeout', statusHandler(MONITOR_STATUS.FAILED, 'sessionFocus.progressTimeout')],
  ['run.cancelled', statusHandler(MONITOR_STATUS.CANCELLED, 'sessionFocus.progressCancelled')],
  ['session.cancelled', statusHandler(MONITOR_STATUS.CANCELLED, 'sessionFocus.progressCancelled')],
  ['permission.requested', statusHandler(MONITOR_STATUS.WAITING_APPROVAL, 'sessionFocus.progressWaitApproval')],
  ['question.request', statusHandler(MONITOR_STATUS.WAITING_QUESTION, 'sessionFocus.progressWaitQuestion')],
])

/**
 * 从事件 data 中安全读取字符串字段。
 *
 * @param data - 事件数据字典
 * @param field - 字段名
 * @returns 字符串值（非字符串返回空串）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function stringField(data: Record<string, unknown>, field: string): string {
  const value = data[field]
  return typeof value === 'string' ? value : ''
}

/**
 * 将未知事件 data 收窄为普通字符串键字典。
 *
 * @param value - 事件原始 data
 * @returns 非数组对象字典（否则空对象）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function asDataRecord(value: unknown): Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
    ? value as Record<string, unknown>
    : {}
}

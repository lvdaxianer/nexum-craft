import { translate } from '@/i18n'
import { MONITOR_STATUS } from './constants'
import type { SessionMonitorStatus } from './types'

const STATUS_LABEL_KEYS: Record<SessionMonitorStatus, string> = {
  [MONITOR_STATUS.WAITING_APPROVAL]: 'sessionFocus.statusWaitingApproval',
  [MONITOR_STATUS.WAITING_QUESTION]: 'sessionFocus.statusWaitingQuestion',
  [MONITOR_STATUS.RUNNING]: 'sessionFocus.statusRunning',
  [MONITOR_STATUS.FAILED]: 'sessionFocus.statusFailed',
  [MONITOR_STATUS.COMPLETED]: 'sessionFocus.statusCompleted',
  [MONITOR_STATUS.CANCELLED]: 'sessionFocus.statusCancelled',
  [MONITOR_STATUS.IDLE]: 'sessionFocus.statusIdle',
}

const STATUS_TONES: Record<SessionMonitorStatus, string> = {
  [MONITOR_STATUS.WAITING_APPROVAL]: 'waiting',
  [MONITOR_STATUS.WAITING_QUESTION]: 'waiting',
  [MONITOR_STATUS.RUNNING]: 'running',
  [MONITOR_STATUS.FAILED]: 'failed',
  [MONITOR_STATUS.COMPLETED]: 'done',
  [MONITOR_STATUS.CANCELLED]: 'idle',
  [MONITOR_STATUS.IDLE]: 'idle',
}

/**
 * 返回监控状态的本地化文字标签（不依赖颜色单独表达状态）。
 *
 * @param status 监控状态枚举
 * @returns 本地化状态文字
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function monitorStatusLabel(status: SessionMonitorStatus): string {
  return translate(STATUS_LABEL_KEYS[status] ?? STATUS_LABEL_KEYS[MONITOR_STATUS.IDLE])
}

/**
 * 返回状态对应的视觉色调类名片段（is-running / is-waiting / is-done / is-failed / is-idle）。
 *
 * @param status 监控状态枚举
 * @returns 色调类名片段
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function monitorStatusTone(status: SessionMonitorStatus): string {
  return STATUS_TONES[status] ?? 'idle'
}

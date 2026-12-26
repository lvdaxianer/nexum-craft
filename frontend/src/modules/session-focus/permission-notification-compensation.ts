import { getSessionBindingRequest } from '@/modules/session/api'
import { sendPwaSystemNotification } from '@/utils/system-notify'
import {
  MONITOR_STATUS,
  PERMISSION_COMPENSATION_MAX_SESSIONS,
  PERMISSION_NOTIFICATION_TAG,
  PERMISSION_SESSION_ID_CACHE_TTL_MS,
} from './constants'
import { listSessionPendingPermissions, type PendingPermissionInfo } from './permission-notification-gateway'
import { formatPermissionNotification, type PermissionAlertInput, type PermissionAlertItem } from './permission-notify-scheduler'
import { targetFromMonitorItem, type MonitorTarget, type SessionMonitorItem } from './types'

/**
 * 筛选需要参与补偿查询的会话目标：仅运行中或待审批，按稳定键去重并封顶最大会话数。
 *
 * @param items 当前可获得的监控列表
 * @returns 有界候选会话数组（最多 PERMISSION_COMPENSATION_MAX_SESSIONS 个）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function selectCompensationItems(items: readonly SessionMonitorItem[]): SessionMonitorItem[] {
  const seen = new Set<string>()
  const selected: SessionMonitorItem[] = []
  for (const item of items) {
    // 跳过已处理键、非活跃/非待审批状态项
    if (seen.has(item.key)) continue
    if (item.status !== MONITOR_STATUS.RUNNING && item.status !== MONITOR_STATUS.WAITING_APPROVAL) continue
    seen.add(item.key)
    selected.push(item)
    if (selected.length >= PERMISSION_COMPENSATION_MAX_SESSIONS) break
  }
  return selected
}

/**
 * 以固定并发度顺序消化任务列表（无第三方库、单线程游标递增）。
 *
 * @param items 待处理项数组
 * @param concurrency 最大并发 worker 数
 * @param worker 单项异步处理函数
 * @returns 全部批次处理完成 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export async function runBoundedPool<T>(
  items: readonly T[], concurrency: number, worker: (item: T) => Promise<void>,
): Promise<void> {
  let cursor = 0
  const workerCount = Math.min(Math.max(1, concurrency), items.length)
  const runWorker = async (): Promise<void> => {
    while (cursor < items.length) {
      const index = cursor++
      const item = items[index]
      if (item !== undefined) await worker(item)
    }
  }
  await Promise.all(Array.from({ length: workerCount }, () => runWorker()))
}

/**
 * 执行单目标补偿拉取与对账：拉取失败绝不调用 reconcile 清空原批次。
 *
 * @param item 目标监控项
 * @param fetchPending 拉取 pending 授权函数
 * @param reconcile 对账回调
 * @returns 完成 Promise
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export async function runSingleCompensation(
  item: SessionMonitorItem,
  fetchPending: (item: SessionMonitorItem) => Promise<PermissionAlertInput[]>,
  reconcile: (targetKey: string, pending: readonly PermissionAlertInput[]) => void,
): Promise<void> {
  try {
    const pending = await fetchPending(item)
    reconcile(item.key, pending)
  } catch {
    // 网络超时或桥接异常时保留原有批次，等待下次补偿或既有防抖发送
  }
}

/**
 * 创建默认的会话 pending 授权拉取函数（内置工作区 Runtime sessionId 短 TTL 缓存）。
 *
 * @param now 时钟函数（用于缓存过期判断）
 * @returns 按监控项拉取并映射标题后的授权输入列表函数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createDefaultFetchPending(
  now: () => number,
): (item: SessionMonitorItem) => Promise<PermissionAlertInput[]> {
  const sessionIdCache = new Map<string, { id: string; expiresAt: number }>()
  return async (item) => {
    const target = targetFromMonitorItem(item)
    if (!target) throw new Error('PERMISSION_TARGET_INVALID')
    const sessionId = await resolveBridgeSessionId(item, target, now, sessionIdCache)
    const records = await listSessionPendingPermissions(target, sessionId)
    return records.map((record) => toAlertInput(item, record))
  }
}

/**
 * 解析桥接 URL 所需的会话 ID（工作区取绑定 Runtime sessionId 并缓存，快速会话用平台 ID）。
 *
 * @param item 监控项
 * @param target 已解析的会话目标
 * @param now 时钟函数
 * @param cache Runtime ID 缓存 Map
 * @returns 桥接会话 ID
 * @throws Error 无法解析有效会话 ID 时抛出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function resolveBridgeSessionId(
  item: SessionMonitorItem,
  target: MonitorTarget,
  now: () => number,
  cache: Map<string, { id: string; expiresAt: number }>,
): Promise<string> {
  // 快速会话桥接自动把平台 ID 转换为 Runtime ID，无需额外查询
  if (target.kind === 'QUICK') return target.conversationSessionId
  const cached = cache.get(item.key)
  // 缓存命中且未过期时避免每轮补偿重复请求绑定接口
  if (cached && cached.expiresAt > now()) return cached.id
  const binding = await getSessionBindingRequest(target.workspaceId, { skipGlobalLoading: true })
  if (!binding.sessionId) throw new Error('PERMISSION_SESSION_ID_MISSING')
  cache.set(item.key, { id: binding.sessionId, expiresAt: now() + PERMISSION_SESSION_ID_CACHE_TTL_MS })
  return binding.sessionId
}

/**
 * 将网关 pending 记录映射为调度器输入（附加会话标题与目标键）。
 *
 * @param item 监控项
 * @param record 网关 pending 记录
 * @returns 调度器输入
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function toAlertInput(item: SessionMonitorItem, record: PendingPermissionInfo): PermissionAlertInput {
  return {
    targetKey: item.key,
    requestID: record.requestID,
    sessionTitle: item.title || item.key,
    action: record.action,
    resource: record.resource,
    ...(record.reason ? { reason: record.reason } : {}),
  }
}

/**
 * 将 SSE permission.requested 事件 data 转为调度器输入。
 *
 * @param targetKey 目标稳定键
 * @param data 事件原始 data
 * @param requestID 请求 ID
 * @param sessionTitle 已解析的会话标题
 * @returns 调度器输入
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function buildSseAlertInput(
  targetKey: string, data: unknown, requestID: string, sessionTitle: string,
): PermissionAlertInput {
  const record = isRecord(data) ? data : {}
  const reason = readString(record, 'reason')
  return {
    targetKey,
    requestID,
    sessionTitle,
    action: readString(record, 'action'),
    resource: readString(record, 'resource'),
    ...(reason ? { reason } : {}),
  }
}

/**
 * 从事件 data 读取 requestID（兼容 id 字段兜底）。
 *
 * @param data 事件原始 data
 * @returns 非空请求 ID 或空串
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function readPermissionRequestId(data: unknown): string {
  const record = isRecord(data) ? data : {}
  return readString(record, 'requestID') || readString(record, 'id')
}

/**
 * 创建默认通知投递函数：复用平台系统通知开关与固定 tag。
 *
 * @param openTarget 点击后打开目标会话抽屉的回调
 * @returns 批次投递函数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createDefaultPermissionDeliver(
  openTarget: (targetKey: string) => void,
): (items: readonly PermissionAlertItem[]) => void {
  return (items) => {
    const content = formatPermissionNotification(items)
    const first = items[0]
    void sendPwaSystemNotification({
      title: content.title,
      body: content.body,
      tag: PERMISSION_NOTIFICATION_TAG,
      ...(first ? { onClick: () => openTarget(first.targetKey) } : {}),
    })
  }
}

/**
 * 读取字符串字段（非字符串返回空串）。
 *
 * @param record 字典
 * @param key 字段名
 * @returns 字符串值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function readString(record: Record<string, unknown>, key: string): string {
  const value = record[key]
  return typeof value === 'string' ? value : ''
}

/**
 * 判断未知值是否为普通对象字典。
 *
 * @param value 未知值
 * @returns 非空非数组对象时返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

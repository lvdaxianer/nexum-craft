import { MONITOR_GROUP_ACTIVE_LIMIT, MONITOR_GROUP_RECENT_LIMIT, MONITOR_ACTIVE_STATUSES } from './constants'
import type { SessionMonitorItem, SessionMonitorStatus } from './types'

export interface MiniCardGroups {
  active: SessionMonitorItem[]
  recent: SessionMonitorItem[]
}

/** 进行中状态集合（运行中、待审批、待提问，不含失败/完成/取消/空闲）。 */
const ACTIVE_STATUS_SET: ReadonlySet<string> = new Set<string>(MONITOR_ACTIVE_STATUSES)

/**
 * 从主列表与最近目标列表计算小卡片「进行中」与「最近打开」两组行。
 *
 * 进行中按后端已排好的优先级与时间顺序取前 5 条活跃状态项；
 * 最近打开按 recentKeys（默认取 recentItems 顺序，后端已按请求顺序返回）取前 5 条，
 * 并排除 key 已出现在当前「进行中」分组中的会话，保证两组无重复且合计不超过 10 条。
 *
 * @param items 主监控列表（可空数组）
 * @param recentItems 接口返回的最近目标监控列表（可选）
 * @param recentKeys 期望的最近键顺序（缺省时使用 recentItems 数组顺序）
 * @returns 互不重复杂且各自封顶的双分组结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function selectMiniCardGroups(
  items: SessionMonitorItem[],
  recentItems?: SessionMonitorItem[],
  recentKeys?: readonly string[],
): MiniCardGroups {
  const active = (Array.isArray(items) ? items : [])
    .filter((row) => ACTIVE_STATUS_SET.has(row.status))
    .slice(0, MONITOR_GROUP_ACTIVE_LIMIT)
  const activeKeys = new Set(active.map((row) => row.key))
  const byKey = buildLookupMap(items, recentItems)
  const order = recentKeys ?? (recentItems ?? []).map((row) => row.key)
  return { active, recent: resolveRecentRows(order, byKey, activeKeys) }
}

/**
 * 判断状态是否属于进行中分组。
 *
 * @param status 监控状态枚举
 * @returns 属于运行中/待审批/待提问时返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function isActiveMonitorStatus(status: SessionMonitorStatus): boolean {
  return ACTIVE_STATUS_SET.has(status)
}

/**
 * 构建按 key 查找的 Map（recentItems 非空数据覆盖同 key 的旧项）。
 *
 * @param items 主列表
 * @param recentItems 最近目标列表
 * @returns 稳定键到监控项的映射
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function buildLookupMap(
  items: SessionMonitorItem[],
  recentItems?: SessionMonitorItem[],
): Map<string, SessionMonitorItem> {
  const byKey = new Map<string, SessionMonitorItem>()
  for (const row of Array.isArray(items) ? items : []) byKey.set(row.key, row)
  for (const row of Array.isArray(recentItems) ? recentItems : []) byKey.set(row.key, row)
  return byKey
}

/**
 * 按给定键顺序解析最近分组行，跳过已展示在「进行中」或已解析过的重复键。
 *
 * @param order 最近目标键顺序
 * @param byKey 键到监控项的映射
 * @param activeKeys 已进入进行中分组的键集合
 * @returns 最多 MONITOR_GROUP_RECENT_LIMIT 条的最近分组行
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function resolveRecentRows(
  order: readonly string[],
  byKey: Map<string, SessionMonitorItem>,
  activeKeys: ReadonlySet<string>,
): SessionMonitorItem[] {
  const result: SessionMonitorItem[] = []
  const seen = new Set<string>()
  for (const key of order) {
    // 跳过进行中已展示、重复出现或后端未解析到的键
    if (activeKeys.has(key) || seen.has(key)) continue
    const item = byKey.get(key)
    if (!item) continue
    seen.add(key)
    result.push(item)
    if (result.length >= MONITOR_GROUP_RECENT_LIMIT) break
  }
  return result
}

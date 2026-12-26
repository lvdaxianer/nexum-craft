import { HOT_CACHE_SIZE } from './constants'

export interface SessionCacheState {
  hotTargetKeys: string[]
  activeTargetKey: string | null
  drawerOpen: boolean
}

/**
 * 创建初始空的会话缓存放置状态。
 *
 * @returns 初始状态（抽屉关闭、热槽为空）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createSessionCacheState(): SessionCacheState {
  return { hotTargetKeys: [], activeTargetKey: null, drawerOpen: false }
}

/**
 * 在小卡片/抽屉中打开指定目标：前两个自动进入热槽，后续进入温缓存槽，绝不隐式挤掉热槽。
 *
 * @param state 当前状态
 * @param targetKey 目标稳定键
 * @returns 新状态对象（不可变更新）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function openSessionInCache(state: SessionCacheState, targetKey: string): SessionCacheState {
  const isHot = state.hotTargetKeys.includes(targetKey)
  if (isHot) return { ...state, activeTargetKey: targetKey, drawerOpen: true }
  if (state.hotTargetKeys.length < HOT_CACHE_SIZE) {
    return { ...state, hotTargetKeys: [...state.hotTargetKeys, targetKey], activeTargetKey: targetKey, drawerOpen: true }
  }
  return { ...state, activeTargetKey: targetKey, drawerOpen: true }
}

/**
 * 关闭抽屉但保留热槽实例列表（外层仅隐藏，热槽继续存活）。
 *
 * @param state 当前状态
 * @returns 关闭抽屉后的新状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function closeSessionDrawer(state: SessionCacheState): SessionCacheState {
  return { ...state, activeTargetKey: null, drawerOpen: false }
}

/**
 * 把目标固定到热槽队首并裁剪热尾到最多 2 个。
 *
 * @param state 当前状态
 * @param targetKey 要固定的目标键
 * @returns 更新后的状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function pinSessionToHot(state: SessionCacheState, targetKey: string): SessionCacheState {
  const nextHot = [targetKey, ...state.hotTargetKeys.filter((key) => key !== targetKey)].slice(0, HOT_CACHE_SIZE)
  return { ...state, hotTargetKeys: nextHot }
}

/**
 * 将目标从热槽移出（若它仍是当前活动目标，会自然转入温缓存槽显示）。
 *
 * @param state 当前状态
 * @param targetKey 要移出的目标键
 * @returns 更新后的状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function unpinSessionFromHot(state: SessionCacheState, targetKey: string): SessionCacheState {
  return { ...state, hotTargetKeys: state.hotTargetKeys.filter((key) => key !== targetKey) }
}

/**
 * 计算当前应由 KeepAlive 温缓存槽渲染的目标键；与热槽严格互斥。
 *
 * @param state 当前状态
 * @returns 温槽活动键或 null（抽屉关闭/热槽目标时）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function resolveActiveWarmKey(state: SessionCacheState): string | null {
  const active = state.activeTargetKey
  if (!state.drawerOpen || !active) return null
  return state.hotTargetKeys.includes(active) ? null : active
}

/**
 * 计算 KeepAlive 的 max 属性：总包装器上限减去热槽占用，最少保留 1。
 *
 * @param cacheLimit 用户配置的聊天视图缓存上限
 * @param hotCount 当前热槽数量
 * @returns 温缓存 KeepAlive max 值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function computeWarmKeepAliveMax(cacheLimit: number, hotCount: number): number {
  return Math.max(1, cacheLimit - Math.max(0, hotCount))
}

/**
 * 判断指定热槽当前是否可见（仅抽屉打开且为目标时可见；其它热槽仍挂载但 display:none）。
 *
 * @param state 当前状态
 * @param targetKey 热槽目标键
 * @returns 是否可见
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function isHotSlotVisible(state: SessionCacheState, targetKey: string): boolean {
  return state.drawerOpen && state.activeTargetKey === targetKey && state.hotTargetKeys.includes(targetKey)
}

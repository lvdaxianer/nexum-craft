import { computed, shallowRef, type ComputedRef, type ShallowRef } from 'vue'
import {
  MONITOR_RECENT_QUERY_LIMIT,
  RECENT_OPENED_MAX_STORED,
  RECENT_OPENED_STORAGE_PREFIX,
} from './constants'
import type { KeyValueStorage } from './cache-preference'
import { parseFocusTarget } from './types'

/**
 * 单条最近打开记录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export interface RecentOpenedEntry {
  key: string
  openedAt: string
}

/**
 * 固定归属用户的最近打开追踪器接口。
 *
 * entries 为响应式条目引用；topKeys 按打开时间倒序返回前 N 个键；
 * recordOpen 负责去重置顶并持久化；reset 清空当前用户记录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export interface RecentOpenedTracker {
  entries: ShallowRef<RecentOpenedEntry[]>
  topKeys: (limit?: number) => string[]
  recordOpen: (targetKey: string, openedAt?: string) => void
  reset: () => void
}

/**
 * 跟随当前登录用户动态解析的最近打开追踪器视图接口。
 *
 * entries 为计算属性，切换用户后自动指向新用户持久化记录，避免跨用户共享同一可变数组引用。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export interface DynamicRecentOpenedTracker {
  entries: ComputedRef<RecentOpenedEntry[]>
  topKeys: (limit?: number) => string[]
  recordOpen: (targetKey: string) => void
  reset: () => void
}

/**
 * 创建按用户隔离的最近打开会话追踪器。
 *
 * 存储键按 ownerId 后缀隔离；匿名（ownerId 为空）仅在内存记录不写入持久化。
 * 读取时严格校验 JSON 与目标键格式，损坏数据静默降级为空列表。
 *
 * @param storage 键值存储适配器
 * @param ownerId 当前平台用户 ID（可选）
 * @returns 最近打开追踪器实例
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createRecentOpenedTracker(
  storage: KeyValueStorage,
  ownerId?: string,
): RecentOpenedTracker {
  const cleanOwner = ownerId?.trim() ?? ''
  const storageKey = cleanOwner ? `${RECENT_OPENED_STORAGE_PREFIX}:${cleanOwner}` : ''
  const entries = shallowRef<RecentOpenedEntry[]>(readInitialEntries(storage, storageKey))

  function persist(next: RecentOpenedEntry[]): void {
    // 匿名会话或未配置存储键时不写入 localStorage
    if (!storageKey) return
    try {
      storage.setItem(storageKey, JSON.stringify(next))
    } catch {
      // 浏览器配额或隐私模式写入失败不影响内存态交互
    }
  }

  function recordOpen(targetKey: string, openedAt: string = new Date().toISOString()): void {
    // 非合法会话目标键直接忽略，防止脏数据进入小卡片查询参数
    if (!parseFocusTarget(targetKey)) return
    const deduped = entries.value.filter((entry) => entry.key !== targetKey)
    const next = [{ key: targetKey, openedAt }, ...deduped].slice(0, RECENT_OPENED_MAX_STORED)
    entries.value = next
    persist(next)
  }

  function topKeys(limit: number = MONITOR_RECENT_QUERY_LIMIT): string[] {
    return entries.value.slice(0, Math.max(0, limit)).map((entry) => entry.key)
  }

  function reset(): void {
    entries.value = []
    persist([])
  }

  return { entries, topKeys, recordOpen, reset }
}

/**
 * 在 Vue 组件内使用随当前用户 ID 动态切换的最近打开追踪器。
 *
 * 每个调用方持有本地缓存实例，ownerId 变化时自动重读对应用户的持久化列表，
 * 不使用跨组件全局可变缓存，避免测试之间或登出切换用户时串数据。
 *
 * @param getOwnerId 响应式读取当前用户 ID 的函数
 * @returns 带响应式 entries 计算属性的追踪器视图
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function useRecentOpenedTracker(getOwnerId: () => string | undefined): DynamicRecentOpenedTracker {
  let cachedOwner: string | undefined
  let cachedTracker: RecentOpenedTracker | undefined

  function resolveTracker(): RecentOpenedTracker {
    const owner = getOwnerId()?.trim() ?? ''
    // 首次解析或用户身份变化时重建绑定当前用户存储键的实例
    if (!cachedTracker || cachedOwner !== owner) {
      cachedOwner = owner
      cachedTracker = createRecentOpenedTracker(window.localStorage, owner || undefined)
    }
    return cachedTracker
  }

  const entries = computed(() => resolveTracker().entries.value)
  return {
    entries,
    topKeys: (limit?: number) => resolveTracker().topKeys(limit),
    recordOpen: (targetKey: string) => resolveTracker().recordOpen(targetKey),
    reset: () => resolveTracker().reset(),
  }
}

/**
 * 从 localStorage 读取并清洗初始最近打开条目。
 *
 * @param storage 存储适配器
 * @param storageKey 完整存储键（空串表示不持久化）
 * @returns 合法条目列表（最多 RECENT_OPENED_MAX_STORED 条）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function readInitialEntries(storage: KeyValueStorage, storageKey: string): RecentOpenedEntry[] {
  if (!storageKey) return []
  try {
    const raw: unknown = JSON.parse(storage.getItem(storageKey) ?? '[]')
    return normalizeEntries(raw)
  } catch {
    // JSON 损坏或非数组结构时回退为空列表
    return []
  }
}

/**
 * 校验反序列化数组中的每一项字段并去重截断。
 *
 * @param raw 解析后的未知值
 * @returns 清洗后的合法条目数组
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function normalizeEntries(raw: unknown): RecentOpenedEntry[] {
  if (!Array.isArray(raw)) return []
  const seen = new Set<string>()
  const result: RecentOpenedEntry[] = []
  for (const item of raw) {
    // 非对象、非法 targetKey 或缺少时间字段的项一律跳过
    if (!isValidRawEntry(item) || seen.has(item.key)) continue
    seen.add(item.key)
    result.push({ key: item.key, openedAt: item.openedAt })
  }
  return result.slice(0, RECENT_OPENED_MAX_STORED)
}

/**
 * 类型守卫：判断未知项是否为合法最近打开条目结构。
 *
 * @param item 未知候选项
 * @returns 字段完整且 targetKey 合法时返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isValidRawEntry(item: unknown): item is RecentOpenedEntry {
  if (typeof item !== 'object' || item === null) return false
  const candidate = item as Record<string, unknown>
  return typeof candidate.key === 'string'
    && typeof candidate.openedAt === 'string'
    && Boolean(parseFocusTarget(candidate.key))
}

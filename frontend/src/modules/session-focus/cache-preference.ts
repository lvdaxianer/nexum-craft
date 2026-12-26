import { ref, type Ref } from 'vue'
import {
  CARD_COLLAPSED_STORAGE_KEY,
  CHAT_CACHE_LIMIT_STORAGE_KEY,
  DEFAULT_CHAT_CACHE_LIMIT,
  MAX_CHAT_CACHE_LIMIT,
  MIN_CHAT_CACHE_LIMIT,
} from './constants'

export { CARD_COLLAPSED_STORAGE_KEY, CHAT_CACHE_LIMIT_STORAGE_KEY } from './constants'

export interface KeyValueStorage {
  getItem(key: string): string | null
  setItem(key: string, value: string): void
}

export interface SessionCachePreference {
  cacheLimit: Ref<number>
  cardCollapsed: Ref<boolean>
  setChatCacheLimit: (value: number) => number
  setCardCollapsed: (value: boolean) => void
}

/**
 * 创建绑定指定存储介质的会话界面偏好实例（默认缓存 10，范围 2–20）。
 *
 * @param storage 键值存储适配器
 * @returns 响应式偏好引用与更新方法
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createSessionCachePreference(storage: KeyValueStorage): SessionCachePreference {
  const initialLimit = readInitialLimit(storage.getItem(CHAT_CACHE_LIMIT_STORAGE_KEY))
  const initialCollapsed = storage.getItem(CARD_COLLAPSED_STORAGE_KEY) === 'true'
  const cacheLimit = ref(initialLimit)
  const cardCollapsed = ref(initialCollapsed)

  function setChatCacheLimit(value: number): number {
    const next = normalizeLimit(value)
    cacheLimit.value = next
    storage.setItem(CHAT_CACHE_LIMIT_STORAGE_KEY, String(next))
    return next
  }

  function setCardCollapsed(value: boolean): void {
    cardCollapsed.value = value
    storage.setItem(CARD_COLLAPSED_STORAGE_KEY, value ? 'true' : 'false')
  }

  return { cacheLimit, cardCollapsed, setChatCacheLimit, setCardCollapsed }
}

let singleton: SessionCachePreference | undefined

/**
 * 返回绑定浏览器 localStorage 的全局共享偏好单例。
 *
 * @returns 全局会话缓存偏好实例
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function useSessionCachePreference(): SessionCachePreference {
  if (!singleton) singleton = createSessionCachePreference(window.localStorage)
  return singleton
}

/**
 * 读取初始缓存上限：空字符串与 null 视为未配置回退默认值。
 *
 * @param raw localStorage 原始字符串
 * @returns 初始缓存上限
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function readInitialLimit(raw: string | null): number {
  if (raw === null || raw.trim() === '') return DEFAULT_CHAT_CACHE_LIMIT
  return normalizeLimit(Number(raw))
}

/**
 * 规范化缓存上限数值。
 *
 * @param value 原始数值
 * @returns 合法上限
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function normalizeLimit(value: number): number {
  if (!Number.isFinite(value)) return DEFAULT_CHAT_CACHE_LIMIT
  return Math.min(MAX_CHAT_CACHE_LIMIT, Math.max(MIN_CHAT_CACHE_LIMIT, Math.round(value)))
}

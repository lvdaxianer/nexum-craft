import { describe, expect, it } from 'vitest'
import {
  CARD_COLLAPSED_STORAGE_KEY,
  createCardPreference,
  type KeyValueStorage,
} from './card-preference'

/**
 * 创建内存键值存储适配器。
 *
 * @returns 存储实现与底层数据 Map
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function createMemoryStorage(): KeyValueStorage & { data: Map<string, string> } {
  const data = new Map<string, string>()
  return {
    data,
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => { data.set(key, value) },
  }
}

describe('session mini card collapsed preference', () => {
  it('defaults to expanded and persists collapse toggle across reloads', () => {
    const storage = createMemoryStorage()
    const pref = createCardPreference(storage)
    expect(pref.cardCollapsed.value).toBe(false)

    pref.setCardCollapsed(true)
    expect(storage.getItem(CARD_COLLAPSED_STORAGE_KEY)).toBe('true')
    expect(createCardPreference(storage).cardCollapsed.value).toBe(true)

    // 再次展开时持久化值同步变为 false，且存储中不存在聊天缓存键
    pref.setCardCollapsed(false)
    expect(storage.getItem(CARD_COLLAPSED_STORAGE_KEY)).toBe('false')
    expect([...storage.data.keys()]).toEqual([CARD_COLLAPSED_STORAGE_KEY])
  })
})

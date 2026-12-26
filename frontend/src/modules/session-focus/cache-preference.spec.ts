import { describe, expect, it } from 'vitest'
import {
  CHAT_CACHE_LIMIT_STORAGE_KEY,
  CARD_COLLAPSED_STORAGE_KEY,
  createSessionCachePreference,
  type KeyValueStorage,
} from './cache-preference'

function createMemoryStorage(initial: Record<string, string> = {}): KeyValueStorage & { data: Map<string, string> } {
  const data = new Map<string, string>(Object.entries(initial))
  return {
    data,
    getItem: (key: string) => data.get(key) ?? null,
    setItem: (key: string, value: string) => { data.set(key, value) },
  }
}

describe('session cache preference', () => {
  it('defaults chat cache limit to 10 and card expanded state', () => {
    const pref = createSessionCachePreference(createMemoryStorage())
    expect(pref.cacheLimit.value).toBe(10)
    expect(pref.cardCollapsed.value).toBe(false)
  })

  it('persists integer clamped cache limits between 2 and 20 and resets NaN to default', () => {
    const storage = createMemoryStorage()
    const pref = createSessionCachePreference(storage)
    expect(pref.setChatCacheLimit(4)).toBe(4)
    expect(storage.getItem(CHAT_CACHE_LIMIT_STORAGE_KEY)).toBe('4')
    expect(pref.cacheLimit.value).toBe(4)

    expect(pref.setChatCacheLimit(1)).toBe(2)
    expect(pref.setChatCacheLimit(99)).toBe(20)
    expect(pref.setChatCacheLimit(Number.NaN)).toBe(10)
  })

  it('reads persisted preference and restores expanded state after reload', () => {
    const storage = createMemoryStorage({
      [CHAT_CACHE_LIMIT_STORAGE_KEY]: '7',
      [CARD_COLLAPSED_STORAGE_KEY]: 'true',
    })
    const pref = createSessionCachePreference(storage)
    expect(pref.cacheLimit.value).toBe(7)
    expect(pref.cardCollapsed.value).toBe(true)
    pref.setCardCollapsed(false)
    expect(storage.getItem(CARD_COLLAPSED_STORAGE_KEY)).toBe('false')
  })
})

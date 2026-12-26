import { describe, expect, it } from 'vitest'
import { RECENT_OPENED_MAX_STORED } from './constants'
import { createRecentOpenedTracker } from './recent-opened'
import type { KeyValueStorage } from './cache-preference'

const USER_A = 'user-a-001'
const USER_B = 'user-b-001'

/**
 * 创建内存键值存储并返回底层 Map 便于断言持久化键名。
 *
 * @returns 存储适配器与内部数据 Map
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createMemoryStorage(): { storage: KeyValueStorage; data: Map<string, string> } {
  const data = new Map<string, string>()
  return {
    data,
    storage: {
      getItem: (key) => data.get(key) ?? null,
      setItem: (key, value) => { data.set(key, value) },
    },
  }
}

/**
 * 生成合法快速会话目标键（UUID 格式）。
 *
 * @param suffix 尾段标识字符
 * @returns 快速会话监控键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function quickKey(suffix: string): string {
  return `quick:9b7c9d10-1111-4222-8333-44445555${suffix.padStart(4, '0')}`
}

describe('recent-opened tracker', () => {
/**
   * 验证记录顺序最新在前、重复打开去重置顶、按用户存储键隔离以及重读恢复。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('records opens most-recent first, dedupes keys and persists per owner', () => {
    const { storage, data } = createMemoryStorage()
    const tracker = createRecentOpenedTracker(storage, USER_A)
    const k1 = quickKey('0001')
    const k2 = quickKey('0002')
    const k3 = quickKey('0003')

    tracker.recordOpen(k1, '2026-12-26T10:00:00.000Z')
    tracker.recordOpen(k2, '2026-12-26T10:01:00.000Z')
    tracker.recordOpen(k3, '2026-12-26T10:02:00.000Z')
    tracker.recordOpen(k1, '2026-12-26T10:03:00.000Z')

    expect(tracker.topKeys(3)).toEqual([k1, k3, k2])
    // 同一 localStorage 下另一用户读取不到当前用户记录
    expect(createRecentOpenedTracker(storage, USER_B).topKeys(5)).toEqual([])
    expect([...data.keys()]).toEqual([`nexum.sessionFocus.recentOpened:${USER_A}`])
    // 用同一存储重新创建实例后仍能恢复持久化顺序
    expect(createRecentOpenedTracker(storage, USER_A).topKeys(3)).toEqual([k1, k3, k2])
  })

/**
   * 验证持久化数量上限、查询键上限以及非法目标键过滤。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('caps persisted entries at RECENT_OPENED_MAX_STORED and ignores invalid keys', () => {
    const { storage } = createMemoryStorage()
    const tracker = createRecentOpenedTracker(storage, USER_A)
    // 注入非法目标键（包含尖括号或斜杠）不应进入列表
    tracker.recordOpen('quick:bad/key<script>')
    tracker.recordOpen('not-a-target')

    for (let i = 0; i < RECENT_OPENED_MAX_STORED + 5; i += 1) {
      tracker.recordOpen(quickKey(String(i).padStart(4, '0')), `2026-12-26T10:${String(i).padStart(2, '0')}:00.000Z`)
    }

    expect(tracker.entries.value).toHaveLength(RECENT_OPENED_MAX_STORED)
    expect(tracker.topKeys()).toHaveLength(10)
    expect(tracker.topKeys()[0]).toBe(quickKey(String(RECENT_OPENED_MAX_STORED + 4).padStart(4, '0')))
  })

/**
   * 验证损坏的本地 JSON 数据不会导致初始化抛错。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('tolerates corrupted localStorage payloads without throwing', () => {
    const { storage } = createMemoryStorage()
    storage.setItem(`nexum.sessionFocus.recentOpened:${USER_A}`, '{broken-json')
    expect(createRecentOpenedTracker(storage, USER_A).entries.value).toEqual([])
  })
})

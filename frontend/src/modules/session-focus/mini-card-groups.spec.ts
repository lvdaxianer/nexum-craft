import { describe, expect, it } from 'vitest'
import type { SessionMonitorItem, SessionMonitorStatus } from './types'
import { selectMiniCardGroups } from './mini-card-groups'

/**
 * 构造测试监控项（默认 RUNNING 状态）。
 *
 * @param key 稳定键
 * @param status 监控状态
 * @returns 监控项对象
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function item(key: string, status: SessionMonitorStatus = 'RUNNING'): SessionMonitorItem {
  return {
    key, kind: 'QUICK', projectId: null, workspaceId: null, conversationSessionId: key.slice(6),
    title: `标题 ${key}`, status, progressText: `进展 ${key}`, pendingCount: 0,
    taskStartedAt: null, updatedAt: '2026-12-26T12:00:00Z', lastSequence: 1, stale: false,
  }
}

describe('selectMiniCardGroups', () => {
/**
   * 验证 5+5 上限、活跃状态过滤、跨组去重和总条数不超过 10 条。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('limits active to 5 active-status rows and recent to 5 non-overlapping recent rows', () => {
    const active = [
      item('quick:a1', 'WAITING_APPROVAL'), item('quick:a2', 'RUNNING'), item('quick:a3', 'RUNNING'),
      item('quick:a4', 'WAITING_QUESTION'), item('quick:a5', 'RUNNING'), item('quick:a6', 'RUNNING'),
      item('quick:done1', 'COMPLETED'), item('quick:idle1', 'IDLE'), item('quick:fail1', 'FAILED'),
    ]
    const recent = [
      item('quick:a1', 'WAITING_APPROVAL'), item('quick:a2', 'RUNNING'), item('quick:r3', 'COMPLETED'),
      item('quick:r4', 'IDLE'), item('quick:r5', 'FAILED'), item('quick:r6', 'CANCELLED'), item('quick:r7', 'IDLE'),
    ]
    const { active: activeGroup, recent: recentGroup } = selectMiniCardGroups(active, recent)

    // 输入 6 条活跃项加 3 条非活跃项（完成/空闲/失败）
    // 进行中只包含 3 类活跃状态且严格不超过 5 条
    // 前 5 条顺序必须与后端传入顺序完全一致，不做二次重排
    expect(activeGroup.map((row) => row.key)).toEqual(['quick:a1', 'quick:a2', 'quick:a3', 'quick:a4', 'quick:a5'])
    // 最近打开排除已进入进行中前 5 的 a1、a2，其余按 recentItems 顺序补足至 5 条
    // 非活跃的完成、空闲、失败与取消状态允许出现在最近打开组中
    // 补足数量必须恰好为 5 条，第 6 条 r7 不应挤掉前 5 条中的任何一项
    // 下面统一校验跨组键集合不重复且总量受限
    expect(recentGroup.map((row) => row.key)).toEqual(['quick:r3', 'quick:r4', 'quick:r5', 'quick:r6', 'quick:r7'])
    const allKeys = [...activeGroup, ...recentGroup].map((row) => row.key)
    expect(allKeys.length).toBeLessThanOrEqual(10)
    expect(new Set(allKeys).size).toBe(allKeys.length)
  })

/**
   * 验证 recentItems 可选缺省和重复键去重时的稳定性。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('handles undefined recentItems and deduplicates repeated recent entries', () => {
    const onlyActive = selectMiniCardGroups([item('quick:a1')], undefined)
    expect(onlyActive.active).toHaveLength(1)
    // 主列表无最近项时最近分组为空数组，active 保留原项
    expect(onlyActive.recent).toEqual([])

    const repeated = selectMiniCardGroups(
      [],
      [item('quick:r1', 'IDLE'), item('quick:r1', 'IDLE'), item('quick:r2', 'COMPLETED')],
    )
    // 相同键重复出现两次时只保留首次位置，第二个不同键紧随其后
    expect(repeated.recent.map((row) => row.key)).toEqual(['quick:r1', 'quick:r2'])
  })
})

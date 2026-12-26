import { apiClient } from '@/api'
import { MONITOR_DEFAULT_PAGE, MONITOR_PAGE_SIZE, MONITOR_RECENT_QUERY_LIMIT } from './constants'
import type { SessionMonitorPage } from './types'

/**
 * 请求后端跨来源会话监控聚合分页（page 从 0 开始，size 被限制在 1–10，可选 recentKeys）。
 *
 * @param page 页码（0 起始）
 * @param size 每页条数（上限 10）
 * @param signal 可选取消信号（停止轮询时取消在途 HTTP）
 * @param recentKeys 可选最近目标键（逗号拼接传给后端 recentItems，最多 10 个）
 * @returns 监控分页响应数据（含可选 recentItems）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function listSessionMonitors(
  page = MONITOR_DEFAULT_PAGE,
  size = MONITOR_PAGE_SIZE,
  signal?: AbortSignal,
  recentKeys?: readonly string[],
): Promise<SessionMonitorPage> {
  const dedupedRecent = recentKeys ? [...new Set(recentKeys)].slice(0, MONITOR_RECENT_QUERY_LIMIT) : []
  return apiClient.get<SessionMonitorPage>('/session-monitors', {
    query: {
      page: Math.max(0, Math.trunc(page)),
      size: Math.min(MONITOR_PAGE_SIZE, Math.max(1, Math.trunc(size))),
      // 仅在存在最近键时携带 recentKeys，保持默认请求参数完全不变
      ...(dedupedRecent.length > 0 ? { recentKeys: dedupedRecent.join(',') } : {}),
    },
    skipGlobalLoading: true,
    ...(signal ? { signal } : {}),
  })
}

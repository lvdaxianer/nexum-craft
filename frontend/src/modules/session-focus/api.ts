import { apiClient } from '@/api'
import { MONITOR_DEFAULT_PAGE, MONITOR_PAGE_SIZE } from './constants'
import type { SessionMonitorPage } from './types'

/**
 * 请求后端跨来源会话监控聚合分页（page 从 0 开始，size 被限制在 1–10）。
 *
 * @param page 页码（0 起始）
 * @param size 每页条数（上限 10）
 * @param signal 可选取消信号（停止轮询时取消在途 HTTP）
 * @returns 监控分页响应数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function listSessionMonitors(
  page = MONITOR_DEFAULT_PAGE,
  size = MONITOR_PAGE_SIZE,
  signal?: AbortSignal,
): Promise<SessionMonitorPage> {
  return apiClient.get<SessionMonitorPage>('/session-monitors', {
    query: { page: Math.max(0, Math.trunc(page)), size: Math.min(MONITOR_PAGE_SIZE, Math.max(1, Math.trunc(size))) },
    skipGlobalLoading: true,
    ...(signal ? { signal } : {}),
  })
}

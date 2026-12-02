import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { DashboardActivity, DashboardProject, DashboardStats } from './stores/dashboard.store'

/**
 * 查询首页最近项目分页。
 *
 * @param page 页码
 * @param pageSize 页大小
 * @returns 项目分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getDashboardProjects(page: number, pageSize: number) {
  return apiClient.get<PageResult<DashboardProject>>('/dashboard/projects', { query: { page, pageSize } })
}

/**
 * 查询首页动态分页。
 *
 * @param page 页码
 * @param pageSize 页大小
 * @returns 动态分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getDashboardActivities(page: number, pageSize: number) {
  return apiClient.get<PageResult<DashboardActivity>>('/dashboard/activities', { query: { page, pageSize } })
}

/**
 * 查询首页统计数据。
 *
 * @returns 首页统计数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getDashboardStats() {
  return apiClient.get<DashboardStats>('/dashboard/stats')
}

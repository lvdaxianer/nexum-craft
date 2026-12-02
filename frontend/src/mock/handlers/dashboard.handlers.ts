import type { ApiRequest } from '@/api/client'
import type { DashboardStats } from '@/modules/dashboard/stores/dashboard.store'
import { paginate } from './pagination'
import type { MockDatabase, MockRoute } from './core.handlers'

const PROJECTS_PATH = /^\/dashboard\/projects$/
const ACTIVITIES_PATH = /^\/dashboard\/activities$/
const STATS_PATH = /^\/dashboard\/stats$/

/**
 * 返回首页统计数据。
 *
 * @param database Mock 数据库
 * @returns 首页统计数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleStats(database: MockDatabase): DashboardStats {
  return {
    projectCount: database.dashboardProjects.length,
    workspaceCount: database.dashboardProjects.reduce((total, project) => total + project.workspaceCount, 0),
    activeTaskCount: database.dashboardActiveTaskCount,
  }
}

/**
 * 创建首页分页接口处理器。
 *
 * @returns 首页 Mock 路由
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createDashboardHandlers(): MockRoute[] {
  return [
    { method: 'GET', pattern: PROJECTS_PATH, handler: (_request: ApiRequest, database) => paginate(database.dashboardProjects, _request) },
    { method: 'GET', pattern: ACTIVITIES_PATH, handler: (_request: ApiRequest, database) => paginate(database.dashboardActivities, _request) },
    { method: 'GET', pattern: STATS_PATH, handler: (_request: ApiRequest, database) => handleStats(database) },
  ]
}

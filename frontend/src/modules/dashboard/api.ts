import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { DashboardActivity, DashboardProject, DashboardStats } from './stores/dashboard.store'
import { translate } from '@/i18n'

interface BackendDashboardProject extends Omit<DashboardProject, 'id' | 'updatedAt' | 'accent'> {
  id: string
  updatedAt: string
  accent?: string
}

interface BackendDashboardActivity extends Omit<DashboardActivity, 'id'> {
  id: string
}

function accentForType(type: DashboardProject['type']) {
  return type === 'git' ? '#6ee7b7' : type === 'folder' ? '#93c5fd' : '#f9a8d4'
}

function formatUpdatedAt(value: string) {
  const updatedAt = Date.parse(value)
  if (Number.isNaN(updatedAt)) return value
  const elapsedSeconds = Math.max(0, Math.floor((Date.now() - updatedAt) / 1000))
  if (elapsedSeconds < 60) return translate('db.justNow')
  const minutes = Math.floor(elapsedSeconds / 60)
  if (minutes < 60) return translate('db.minutesAgo', { n: minutes })
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return translate('db.hoursAgo', { n: hours })
  const days = Math.floor(hours / 24)
  return days < 30 ? translate('db.daysAgo', { n: days }) : translate('db.earlier')
}

function normalizeProject(project: BackendDashboardProject): DashboardProject {
  return {
    ...project,
    id: String(project.id),
    updatedAt: formatUpdatedAt(project.updatedAt),
    accent: project.accent || accentForType(project.type),
  }
}

function normalizeActivity(activity: BackendDashboardActivity): DashboardActivity {
  return { ...activity, id: String(activity.id) }
}

function normalizePage<TBackend, TFrontend>(
  page: PageResult<TBackend>,
  normalize: (item: TBackend) => TFrontend,
): PageResult<TFrontend> {
  return { ...page, items: page.items.map(normalize) }
}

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
  return apiClient.get<PageResult<BackendDashboardProject>>('/dashboard/projects', { query: { page, pageSize } })
    .then((result) => normalizePage(result, normalizeProject))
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
  return apiClient.get<PageResult<BackendDashboardActivity>>('/dashboard/activities', { query: { page, pageSize } })
    .then((result) => normalizePage(result, normalizeActivity))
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

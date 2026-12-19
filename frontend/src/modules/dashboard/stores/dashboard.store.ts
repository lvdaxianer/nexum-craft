import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { createPageResult, DEFAULT_PAGE, type PageResult } from '@/api/pagination'
import { dashboardActivityFixtures, dashboardProjectFixtures, dashboardStatsFixture } from '@/mock/fixtures/dashboard.fixture'
import { getDashboardActivities, getDashboardProjects, getDashboardStats } from '../api'
import { translate } from '@/i18n'

const DASHBOARD_PAGE_SIZE = 3

export interface DashboardProject {
  id: string
  name: string
  type: 'git' | 'folder' | 'blank'
  workspaceCount: number
  updatedAt: string
  accent: string
}

export interface DashboardActivity {
  id: string
  title: string
  detail: string
  timestamp: string
  tone: 'accent' | 'blue' | 'muted'
}

export interface DashboardStats {
  projectCount: number
  workspaceCount: number
  activeTaskCount: number
}

interface DashboardResponse {
  projects: PageResult<DashboardProject>
  activities: PageResult<DashboardActivity>
  stats: DashboardStats
}

interface DashboardStateRefs {
  projectsState: { value: DashboardProject[] }
  activitiesState: { value: DashboardActivity[] }
  projectPage: { value: PageResult<DashboardProject> }
  activityPage: { value: PageResult<DashboardActivity> }
  statsState: { value: DashboardStats }
}

/**
 * 将未知异常转换为用户可执行的首页错误提示。
 *
 * @param error API 异常
 * @returns 用户可读错误信息
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function getErrorMessage(error: unknown) {
  return error instanceof Error ? error.message : translate('db.loadFailed')
}

/**
 * 并行读取首页的分页列表和统计数据。
 *
 * @returns 首页接口聚合结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
async function fetchDashboardData(): Promise<DashboardResponse> {
  const [projects, activities, stats] = await Promise.all([
    getDashboardProjects(DEFAULT_PAGE, DASHBOARD_PAGE_SIZE),
    getDashboardActivities(DEFAULT_PAGE, DASHBOARD_PAGE_SIZE),
    getDashboardStats(),
  ])
  return { projects, activities, stats }
}

/**
 * 将首页接口结果按稳定标识合并到当前状态。
 *
 * @param data 首页接口聚合结果
 * @param state 首页状态引用
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function applyDashboardData(
  data: DashboardResponse,
  state: DashboardStateRefs,
) {
  state.projectsState.value = data.projects.items
  state.activitiesState.value = data.activities.items
  state.projectPage.value = data.projects
  state.activityPage.value = data.activities
  state.statsState.value = data.stats
}

export const useDashboardStore = defineStore('dashboard', () => {
  const isRefreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const projectsState = shallowRef<DashboardProject[]>(isHttpApiMode ? [] : [...dashboardProjectFixtures])
  const activitiesState = shallowRef<DashboardActivity[]>(isHttpApiMode ? [] : [...dashboardActivityFixtures])
  const statsState = shallowRef<DashboardStats>(isHttpApiMode
    ? { projectCount: 0, workspaceCount: 0, activeTaskCount: 0 }
    : { ...dashboardStatsFixture })
  const projectPage = shallowRef<PageResult<DashboardProject>>(createPageResult(projectsState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE))
  const activityPage = shallowRef<PageResult<DashboardActivity>>(createPageResult(activitiesState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE))
  const projectCount = computed(() => statsState.value.projectCount)
  const workspaceCount = computed(() => statsState.value.workspaceCount)
  const activeTaskCount = computed(() => statsState.value.activeTaskCount)
  let requestSequence = 0

  function reset() {
    requestSequence += 1
    projectsState.value = isHttpApiMode ? [] : [...dashboardProjectFixtures]
    activitiesState.value = isHttpApiMode ? [] : [...dashboardActivityFixtures]
    statsState.value = isHttpApiMode
      ? { projectCount: 0, workspaceCount: 0, activeTaskCount: 0 }
      : { ...dashboardStatsFixture }
    projectPage.value = createPageResult(projectsState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE)
    activityPage.value = createPageResult(activitiesState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE)
    errorMessage.value = ''
  }

  /**
   * 通过分页 API 刷新首页数据，并在请求期间保留原有内容。
   *
   * @returns 是否刷新成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function loadDashboard(): Promise<boolean> {
    if (isRefreshing.value) return false
    const currentSequence = ++requestSequence
    isRefreshing.value = true
    errorMessage.value = ''
    try {
      const data = await fetchDashboardData()
      if (currentSequence !== requestSequence) return false
      applyDashboardData(data, { projectsState, activitiesState, projectPage, activityPage, statsState })
      return true
    } catch (error) {
      if (currentSequence === requestSequence) errorMessage.value = getErrorMessage(error)
      return false
    } finally {
      if (currentSequence === requestSequence) isRefreshing.value = false
    }
  }

  /**
   * 按标识读取首页项目，供展示组件解析稳定引用。
   *
   * @param id 项目标识
   * @returns 项目或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function getProjectById(id: string) {
    return projectsState.value.find((project) => project.id === id)
  }

  /**
   * 按标识读取首页动态，供展示组件解析稳定引用。
   *
   * @param id 动态标识
   * @returns 动态或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function getActivityById(id: string) {
    return activitiesState.value.find((activity) => activity.id === id)
  }

  return {
    activeTaskCount,
    activitiesState,
    activityPage,
    errorMessage,
    getActivityById,
    getProjectById,
    isRefreshing,
    loadDashboard,
    projectCount,
    projectPage,
    projectsState,
    reset,
    workspaceCount,
  }
})

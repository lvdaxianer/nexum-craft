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

interface ModuleLoadOptions<T> {
  request: () => Promise<T>
  apply: (data: T) => void
  loading: { value: boolean }
  error: { value: string }
  sequence: { value: number }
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
 * 执行单个工作台模块请求并保护旧响应不覆盖新状态。
 *
 * @param options 模块请求、状态和结果处理器
 * @returns 请求是否成功应用
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
async function loadModule<T>(options: ModuleLoadOptions<T>): Promise<boolean> {
  // 同一模块已有请求时保持单飞，避免重复点击产生无效并发请求。
  if (options.loading.value) return false
  const currentSequence = ++options.sequence.value
  options.loading.value = true
  options.error.value = ''
  try {
    const data = await options.request()
    // 只允许当前请求提交结果，避免旧响应覆盖用户后续操作。
    if (currentSequence !== options.sequence.value) return false
    options.apply(data)
    return true
  } catch (error) {
    // 旧请求失败时不污染当前模块的错误状态。
    if (currentSequence === options.sequence.value) options.error.value = getErrorMessage(error)
    return false
  } finally {
    if (currentSequence === options.sequence.value) options.loading.value = false
  }
}

export const useDashboardStore = defineStore('dashboard', () => {
  const isStatsRefreshing = shallowRef(false)
  const isProjectsRefreshing = shallowRef(false)
  const isActivitiesRefreshing = shallowRef(false)
  const statsError = shallowRef('')
  const projectsError = shallowRef('')
  const activitiesError = shallowRef('')
  const projectsState = shallowRef<DashboardProject[]>(isHttpApiMode ? [] : [...dashboardProjectFixtures])
  const activitiesState = shallowRef<DashboardActivity[]>(isHttpApiMode ? [] : [...dashboardActivityFixtures])
  const statsState = shallowRef<DashboardStats>(isHttpApiMode
    ? { projectCount: 0, workspaceCount: 0, activeTaskCount: 0 }
    : { ...dashboardStatsFixture })
  const projectPage = shallowRef<PageResult<DashboardProject>>(createPageResult(projectsState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE))
  const activityPage = shallowRef<PageResult<DashboardActivity>>(createPageResult(activitiesState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE))
  const hasStatsLoaded = shallowRef(!isHttpApiMode)
  const projectCount = computed(() => statsState.value.projectCount)
  const workspaceCount = computed(() => statsState.value.workspaceCount)
  const activeTaskCount = computed(() => statsState.value.activeTaskCount)
  const isRefreshing = computed(() => isStatsRefreshing.value
    || isProjectsRefreshing.value || isActivitiesRefreshing.value)
  const errorMessage = computed(() => statsError.value || projectsError.value || activitiesError.value)
  const statsSequence = { value: 0 }
  const projectsSequence = { value: 0 }
  const activitiesSequence = { value: 0 }

  function reset() {
    statsSequence.value += 1
    projectsSequence.value += 1
    activitiesSequence.value += 1
    projectsState.value = isHttpApiMode ? [] : [...dashboardProjectFixtures]
    activitiesState.value = isHttpApiMode ? [] : [...dashboardActivityFixtures]
    statsState.value = isHttpApiMode
      ? { projectCount: 0, workspaceCount: 0, activeTaskCount: 0 }
      : { ...dashboardStatsFixture }
    projectPage.value = createPageResult(projectsState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE)
    activityPage.value = createPageResult(activitiesState.value, DEFAULT_PAGE, DASHBOARD_PAGE_SIZE)
    hasStatsLoaded.value = !isHttpApiMode
    statsError.value = ''
    projectsError.value = ''
    activitiesError.value = ''
  }

  /**
   * 独立加载工作台统计模块。
   *
   * @returns 请求是否成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-28
   */
  async function loadStats(): Promise<boolean> {
    return loadModule({
      request: getDashboardStats,
      apply: (data) => { statsState.value = data; hasStatsLoaded.value = true },
      loading: isStatsRefreshing,
      error: statsError,
      sequence: statsSequence,
    })
  }

  /**
   * 独立加载工作台最近项目模块。
   *
   * @returns 请求是否成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-28
   */
  async function loadProjects(): Promise<boolean> {
    return loadModule({
      request: () => getDashboardProjects(DEFAULT_PAGE, DASHBOARD_PAGE_SIZE),
      apply: (data) => { projectsState.value = data.items; projectPage.value = data },
      loading: isProjectsRefreshing,
      error: projectsError,
      sequence: projectsSequence,
    })
  }

  /**
   * 独立加载工作台最近动态模块。
   *
   * @returns 请求是否成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-28
   */
  async function loadActivities(): Promise<boolean> {
    return loadModule({
      request: () => getDashboardActivities(DEFAULT_PAGE, DASHBOARD_PAGE_SIZE),
      apply: (data) => { activitiesState.value = data.items; activityPage.value = data },
      loading: isActivitiesRefreshing,
      error: activitiesError,
      sequence: activitiesSequence,
    })
  }

  /**
   * 同时触发三个独立工作台模块的刷新。
   *
   * @returns 三个模块是否全部成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-28
   */
  async function loadDashboard(): Promise<boolean> {
    const results = await Promise.all([loadStats(), loadProjects(), loadActivities()])
    return results.every(Boolean)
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
    activitiesError,
    isActivitiesRefreshing,
    activityPage,
    errorMessage,
    hasStatsLoaded,
    getActivityById,
    getProjectById,
    isRefreshing,
    isProjectsRefreshing,
    isStatsRefreshing,
    loadActivities,
    loadDashboard,
    loadProjects,
    loadStats,
    projectsError,
    projectCount,
    projectPage,
    projectsState,
    reset,
    statsError,
    workspaceCount,
  }
})

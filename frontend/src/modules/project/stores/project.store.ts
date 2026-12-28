import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { archiveProjectRequest, createProjectRequest, deleteProjectRequest, getProjectRequest, getProjectSummaryRequest, listProjectOptionsRequest, listProjectsRequest, provisionProjectRequest, restoreProjectRequest, updateProjectMetadataRequest, updateProjectRepositoriesRequest, DEFAULT_PROJECT_PAGE, DEFAULT_PROJECT_PAGE_SIZE, MAX_PROJECT_PAGE_SIZE, type ProjectInput, type ProjectListQuery, type ProjectMetadataInput, type ProjectOption, type ProjectPage, type ProjectProvisionInput, type ProjectRepositoryInput, type ProjectRepositoryRecord, type ProjectSummary } from '../api'
import { projectFixtures } from '@/mock/fixtures/project.fixture'
import { translate } from '@/i18n'

export type ProjectType = 'git' | 'folder' | 'blank'
export type ProjectScenario = 'qa' | 'delivery' | 'custom'

export interface ProjectRecord {
  id: string
  name: string
  description: string
  scenario: ProjectScenario
  type: ProjectType
  source: string
  repositories?: ProjectRepositoryRecord[]
  textModelId: string
  multimodalModelId: string
  templateId?: string
  templateVersion?: number
  templateName?: string
  textModel?: ProjectModelSummary
  multimodalModel?: ProjectModelSummary
  workspaceCount: number
  memberCount: number
  members?: Array<{ id: string; name: string; role: string }>
  archived?: boolean
  updatedAt: string
  accent: string
}

export interface ProjectModelSummary {
  id: string
  name: string
  model: string
  type: 'text-generation' | 'multimodal'
  enabled: boolean
}

export interface ProjectDetailState {
  project?: ProjectRecord
  loading: boolean
  error: string
  revision: number
}

const emptyProjectPage: ProjectPage = {
  items: [],
  page: DEFAULT_PROJECT_PAGE,
  pageSize: DEFAULT_PROJECT_PAGE_SIZE,
  total: 0,
  totalPages: 0,
}

export const projectTypeLabels: Record<ProjectType, string> = {
  get git() { return translate('ws.projectTypeGit') },
  get folder() { return translate('ws.projectTypeFolder') },
  get blank() { return translate('ws.projectTypeBlank') },
}

export const projectScenarioLabels: Record<ProjectScenario, string> = {
  get qa() { return translate('pj.scenarioQa') },
  get delivery() { return translate('pj.scenarioDelivery') },
  get custom() { return translate('pj.scenarioCustom') },
}

export const useProjectStore = defineStore('project', () => {
  const projectState = shallowRef<ProjectRecord[]>(isHttpApiMode ? [] : [...projectFixtures])
  const projectPage = shallowRef<ProjectPage>(isHttpApiMode ? emptyProjectPage : {
    ...emptyProjectPage,
    items: [...projectFixtures],
    total: projectFixtures.length,
    totalPages: 1,
  })
  const activeTotal = shallowRef(projectFixtures.filter((project) => !project.archived).length)
  const archivedTotal = shallowRef(projectFixtures.filter((project) => project.archived).length)
  const isRefreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const isSummaryRefreshing = shallowRef(false)
  const summaryErrorMessage = shallowRef('')
  const summaryLoaded = shallowRef(false)
  const projectOptions = shallowRef<ProjectOption[]>([])
  const projectOptionsLoading = shallowRef(false)
  const projectOptionsError = shallowRef('')
  const projectOptionsLoaded = shallowRef(false)
  const projectDetailStates = shallowRef<Record<string, ProjectDetailState>>({})
  const projectCount = computed(() => projectPage.value.total)
  const currentListQuery = shallowRef<ProjectListQuery>({ page: DEFAULT_PROJECT_PAGE, pageSize: DEFAULT_PROJECT_PAGE_SIZE, like: '', archived: false })
  let listRequestRevision = 0
  let summaryRequestRevision = 0

  function reset() {
    projectState.value = isHttpApiMode ? [] : [...projectFixtures]
    projectPage.value = isHttpApiMode ? emptyProjectPage : { ...emptyProjectPage, items: [...projectFixtures], total: projectFixtures.length, totalPages: 1 }
    activeTotal.value = projectFixtures.filter((project) => !project.archived).length
    archivedTotal.value = projectFixtures.filter((project) => project.archived).length
    currentListQuery.value = { page: DEFAULT_PROJECT_PAGE, pageSize: DEFAULT_PROJECT_PAGE_SIZE, like: '', archived: false }
    listRequestRevision += 1
    summaryRequestRevision += 1
    projectDetailStates.value = {}
    errorMessage.value = ''
    isSummaryRefreshing.value = false
    summaryErrorMessage.value = ''
    summaryLoaded.value = false
    projectOptions.value = []
    projectOptionsLoading.value = false
    projectOptionsError.value = ''
    projectOptionsLoaded.value = false
  }

  function normalizeListQuery(query: ProjectListQuery): Required<ProjectListQuery> {
    return {
      page: Math.max(DEFAULT_PROJECT_PAGE, Math.floor(query.page ?? DEFAULT_PROJECT_PAGE)),
      pageSize: Math.min(MAX_PROJECT_PAGE_SIZE, Math.max(1, Math.floor(query.pageSize ?? DEFAULT_PROJECT_PAGE_SIZE))),
      like: query.like?.trim() ?? '',
      archived: query.archived ?? false,
    }
  }

  async function reloadCurrentProjects() {
    return loadProjects(currentListQuery.value)
  }

  function getProjectDetailState(id: string): ProjectDetailState {
    return projectDetailStates.value[id] ?? { loading: false, error: '', revision: 0 }
  }

  function updateProjectDetailState(id: string, patch: Partial<ProjectDetailState>) {
    projectDetailStates.value = { ...projectDetailStates.value, [id]: { ...getProjectDetailState(id), ...patch } }
  }

  function mergeProject(project: ProjectRecord) {
    projectState.value = projectState.value.some((item) => item.id === project.id)
      ? projectState.value.map((item) => item.id === project.id ? project : item)
      : [project, ...projectState.value]
  }

  /**
   * 从 API 刷新项目列表，并保留刷新前的内容。
   * @return 是否刷新成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function archiveProject(id: string) {
    const updated = await archiveProjectRequest(id)
    projectState.value = projectState.value.map((item) => item.id === id ? updated : item)
    if (getProjectDetailState(id).project) updateProjectDetailState(id, { project: updated })
    await reloadCurrentProjects()
    await loadProjectSummary()
    return updated
  }

  async function restoreProject(id: string) {
    const updated = await restoreProjectRequest(id)
    projectState.value = projectState.value.map((item) => item.id === id ? updated : item)
    if (getProjectDetailState(id).project) updateProjectDetailState(id, { project: updated })
    await reloadCurrentProjects()
    await loadProjectSummary()
    return updated
  }

  /**
   * 逻辑删除项目并清理前端列表与详情缓存。
   * @param id 项目标识
   * @return 删除完成
   * @author lvdaxianer@yeah.net
   * @date 2026-12-10
   */
  async function deleteProject(id: string) {
    await deleteProjectRequest(id)
    projectState.value = projectState.value.filter((item) => item.id !== id)
    const next = { ...projectDetailStates.value }
    delete next[id]
    projectDetailStates.value = next
    await reloadCurrentProjects()
    await loadProjectSummary()
  }

  async function loadProjects(query: ProjectListQuery = currentListQuery.value) {
    const normalizedQuery = normalizeListQuery(query)
    currentListQuery.value = normalizedQuery
    const revision = ++listRequestRevision
    isRefreshing.value = true
    errorMessage.value = ''
    try {
      const page = await listProjectsRequest(normalizedQuery)
      if (revision !== listRequestRevision) return false
      projectState.value = page.items
      projectPage.value = page
      return true
    } catch (error) {
      if (revision === listRequestRevision) errorMessage.value = error instanceof Error ? error.message : translate('pj.listLoadFailed')
      return false
    } finally {
      if (revision === listRequestRevision) isRefreshing.value = false
    }
  }

  /**
   * 独立刷新项目页签汇总，避免卡片分页或筛选结果覆盖全量数量。
   * @return 是否刷新成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-28
   */
  async function loadProjectSummary() {
    const revision = ++summaryRequestRevision
    isSummaryRefreshing.value = true
    summaryErrorMessage.value = ''
    try {
      const summary = await getProjectSummaryRequest()
      if (!isCurrentSummaryRevision(revision)) return false
      applyProjectSummary(summary)
      return true
    } catch (error) {
      if (isCurrentSummaryRevision(revision)) summaryErrorMessage.value = error instanceof Error ? error.message : translate('pj.listLoadFailed')
      return false
    } finally {
      if (isCurrentSummaryRevision(revision)) isSummaryRefreshing.value = false
    }
  }

  /** 首次展开项目筛选器时加载轻量选项，并隔离筛选器错误。 */
  async function loadProjectOptions(): Promise<boolean> {
    if (projectOptionsLoaded.value) return true
    if (projectOptionsLoading.value) return false
    projectOptionsLoading.value = true
    projectOptionsError.value = ''
    try {
      projectOptions.value = await listProjectOptionsRequest()
      projectOptionsLoaded.value = true
      return true
    } catch (error) {
      projectOptionsError.value = error instanceof Error ? error.message : translate('pj.listLoadFailed')
      return false
    } finally {
      projectOptionsLoading.value = false
    }
  }

  /**
   * 判断项目汇总响应是否仍属于当前请求。
   * @param revision 请求版本号
   * @return 是否为当前请求
   * @author lvdaxianer@yeah.net
   * @date 2026-12-28
   */
  function isCurrentSummaryRevision(revision: number): boolean {
    return revision === summaryRequestRevision
  }

  /**
   * 将服务端项目汇总写入独立状态。
   * @param summary 项目汇总
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-28
   */
  function applyProjectSummary(summary: ProjectSummary): void {
    activeTotal.value = summary.activeCount
    archivedTotal.value = summary.archivedCount
    summaryLoaded.value = true
  }

  async function loadProjectDetail(id: string) {
    const revision = getProjectDetailState(id).revision + 1
    updateProjectDetailState(id, { loading: true, error: '', revision })
    try {
      const project = await getProjectRequest(id)
      if (getProjectDetailState(id).revision !== revision) return undefined
      mergeProject(project)
      updateProjectDetailState(id, { project, loading: false, error: '' })
      return project
    } catch (error) {
      if (getProjectDetailState(id).revision === revision) {
        updateProjectDetailState(id, { loading: false, error: error instanceof Error ? error.message : translate('pj.detailLoadFailed') })
      }
      return undefined
    }
  }

  function getProjectById(id: string) {
    return getProjectDetailState(id).project ?? projectState.value.find((project) => project.id === id)
  }

  /**
   * 通过 API 创建项目，并在成功后增量更新列表。
   * @param input 项目资料
   * @return 新项目
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function createProject(input: ProjectInput) {
    const project = await createProjectRequest(input)
    await reloadCurrentProjects()
    await loadProjectSummary()
    return project
  }

  /**
   * 更新项目资料并增量同步列表与详情缓存。
   * @param id 项目标识
   * @param metadata 项目名称和描述
   * @return 服务端返回的项目
   * @author lvdaxianer@yeah.net
   * @date 2026-12-13
   */
  async function updateProject(id: string, metadata: ProjectMetadataInput) {
    const current = getProjectById(id)
    if (!current) throw new Error(translate('pj.notExists'))
    const updated = await updateProjectMetadataRequest(id, metadata)
    mergeProject(updated)
    if (getProjectDetailState(id).project) updateProjectDetailState(id, { project: updated })
    return updated
  }

  /**
   * 更新项目的完整 Git 仓库列表，并以服务端响应替换详情缓存。
   *
   * @param id 项目标识
   * @param repositories 有序 Git 仓库配置
   * @return 服务端返回的最新项目
   */
  async function updateProjectRepositories(id: string, repositories: ProjectRepositoryInput[]) {
    const current = getProjectById(id)
    if (!current) throw new Error(translate('pj.notExists'))
    const updated = await updateProjectRepositoriesRequest(id, {
      name: current.name,
      description: current.description,
      scenario: current.scenario,
      type: current.type,
      source: repositories[0]?.source.trim() || current.source,
      textModelId: current.textModelId,
      multimodalModelId: current.multimodalModelId,
      repositories,
    })
    mergeProject(updated)
    if (getProjectDetailState(id).project) updateProjectDetailState(id, { project: updated })
    return updated
  }

  async function provisionProject(input: ProjectProvisionInput) {
    const provision = await provisionProjectRequest(input)
    if (provision.project) {
      await reloadCurrentProjects()
      await loadProjectSummary()
    }
    return provision
  }

  return { activeTotal, archiveProject, archivedTotal, createProject, deleteProject, errorMessage, getProjectById, getProjectDetailState, isRefreshing, isSummaryRefreshing, loadProjectDetail, loadProjectOptions, loadProjects, loadProjectSummary, projectCount, projectOptions, projectOptionsError, projectOptionsLoaded, projectOptionsLoading, projectPage, projectState, provisionProject, reset, restoreProject, summaryErrorMessage, summaryLoaded, updateProject, updateProjectRepositories }
})

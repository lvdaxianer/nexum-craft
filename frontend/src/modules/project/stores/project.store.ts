import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { archiveProjectRequest, createProjectRequest, deleteProjectRequest, getProjectRequest, listProjectsRequest, provisionProjectRequest, restoreProjectRequest, updateProjectRequest, type ProjectInput, type ProjectMetadataInput, type ProjectProvisionInput } from '../api'
import { projectFixtures } from '@/mock/fixtures/project.fixture'

export type ProjectType = 'git' | 'folder' | 'blank'
export type ProjectScenario = 'qa' | 'delivery' | 'custom'

export interface ProjectRecord {
  id: string
  name: string
  description: string
  scenario: ProjectScenario
  type: ProjectType
  source: string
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

export const projectTypeLabels: Record<ProjectType, string> = {
  git: 'Git 仓库',
  folder: '普通文件夹',
  blank: '空白探索',
}

export const projectScenarioLabels: Record<ProjectScenario, string> = {
  qa: 'AI 问答',
  delivery: '代码交付',
  custom: '自定义场景',
}

export const useProjectStore = defineStore('project', () => {
  const projectState = shallowRef<ProjectRecord[]>(isHttpApiMode ? [] : [...projectFixtures])
  const isRefreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const projectDetailStates = shallowRef<Record<string, ProjectDetailState>>({})
  const projectCount = computed(() => projectState.value.length)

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
    return updated
  }

  async function restoreProject(id: string) {
    const updated = await restoreProjectRequest(id)
    projectState.value = projectState.value.map((item) => item.id === id ? updated : item)
    if (getProjectDetailState(id).project) updateProjectDetailState(id, { project: updated })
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
  }

  async function loadProjects() {
    if (isRefreshing.value) return false
    isRefreshing.value = true
    errorMessage.value = ''
    try {
      projectState.value = await listProjectsRequest()
      return true
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : '项目列表加载失败，请重试。'
      return false
    } finally {
      isRefreshing.value = false
    }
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
        updateProjectDetailState(id, { loading: false, error: error instanceof Error ? error.message : '项目详情加载失败，请重试。' })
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
    projectState.value = [project, ...projectState.value]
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
    if (!current) throw new Error('项目不存在，无法更新。')
    const updated = await updateProjectRequest(id, {
      ...metadata,
      scenario: current.scenario,
      type: current.type,
      source: current.source,
      textModelId: current.textModelId,
      multimodalModelId: current.multimodalModelId,
    })
    mergeProject(updated)
    if (getProjectDetailState(id).project) updateProjectDetailState(id, { project: updated })
    return updated
  }

  async function provisionProject(input: ProjectProvisionInput) {
    const provision = await provisionProjectRequest(input)
    if (provision.project) projectState.value = [provision.project, ...projectState.value]
    return provision
  }

  return { archiveProject, createProject, deleteProject, errorMessage, getProjectById, getProjectDetailState, isRefreshing, loadProjectDetail, loadProjects, projectCount, projectState, provisionProject, restoreProject, updateProject }
})

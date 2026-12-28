import { reactive, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import {
  createScenarioTemplateRequest,
  deleteScenarioTemplateRequest,
  getScenarioTemplateRequest,
  listScenarioTemplateFormOptionsRequest,
  getScenarioTemplateVersionRequest,
  listScenarioTemplatesRequest,
  listScenarioTemplateVersionsRequest,
  reviewScenarioTemplateRequest,
  setScenarioTemplateEnabledRequest,
  setScenarioTemplatePublicationRequest,
  updateScenarioTemplateRequest,
} from '../scenario-template-api'
import type { PromptOption, SkillOption } from '@/modules/project/template-api'
import type {
  ScenarioTemplateFormInput,
  ScenarioTemplateResource,
  ScenarioTemplateReviewInput,
  ScenarioTemplateVersionDetail,
  ScenarioTemplateVersionListQuery,
  ScenarioTemplateVersionSummary,
} from '../scenario-template.types'

export interface ScenarioTemplateVersionState {
  items: ScenarioTemplateVersionSummary[]
  page: number
  pageSize: number
  total: number
  loading: boolean
  error: string
  detail: ScenarioTemplateVersionDetail | null
  detailLoading: boolean
  detailError: string
}

function createVersionState(): ScenarioTemplateVersionState {
  return { items: [], page: 1, pageSize: 20, total: 0, loading: false, error: '', detail: null, detailLoading: false, detailError: '' }
}

export const useScenarioTemplateStore = defineStore('scenario-template', () => {
  const state = reactive({
    items: [] as ScenarioTemplateResource[],
    page: 1,
    pageSize: 20,
    total: 0,
    loading: false,
    error: '',
    optionsLoading: false,
    optionsError: '',
    promptOptions: [] as PromptOption[],
    skillOptions: [] as SkillOption[],
    detailLoading: {} as Record<string, boolean>,
    detailError: {} as Record<string, string>,
  })
  const pendingActions = shallowRef<Record<string, boolean>>({})
  const versionStates = reactive<Record<string, ScenarioTemplateVersionState>>({})
  const versionRevisions = new Map<string, { list: number; detail: number }>()
  let listRevision = 0
  const detailRevisions = new Map<string, number>()

  function ensureVersionState(id: string): ScenarioTemplateVersionState {
    if (!versionStates[id]) versionStates[id] = createVersionState()
    if (!versionRevisions.has(id)) versionRevisions.set(id, { list: 0, detail: 0 })
    return versionStates[id]
  }

  function findTemplate(id: string): ScenarioTemplateResource | undefined {
    return state.items.find((template) => template.id === id)
  }

  function mergeTemplate(template: ScenarioTemplateResource): ScenarioTemplateResource {
    const index = state.items.findIndex((item) => item.id === template.id)
    state.items = index < 0
      ? [template, ...state.items]
      : state.items.map((item) => item.id === template.id ? template : item)
    return template
  }

  async function loadTemplates(page = state.page): Promise<boolean> {
    const revision = ++listRevision
    state.loading = true
    state.error = ''
    try {
      const result = await listScenarioTemplatesRequest({ page, pageSize: state.pageSize })
      if (revision !== listRevision) return false
      state.items = result.items
      state.page = result.page
      state.pageSize = result.pageSize
      state.total = result.total
      return true
    } catch (error) {
      if (revision === listRevision) state.error = error instanceof Error ? error.message : '场景模板加载失败，请重试。'
      return false
    } finally {
      if (revision === listRevision) state.loading = false
    }
  }

  async function loadFormOptions(): Promise<boolean> {
    if (state.optionsLoading) return true
    state.optionsLoading = true
    state.optionsError = ''
    try {
      const options = await listScenarioTemplateFormOptionsRequest()
      state.promptOptions = options.prompts
      state.skillOptions = options.skills
      return true
    } catch (error) {
      state.optionsError = error instanceof Error ? error.message : '模板选项加载失败，请重试。'
      return false
    } finally {
      state.optionsLoading = false
    }
  }

  async function loadTemplateDetail(id: string): Promise<boolean> {
    const current = findTemplate(id)
    if (current?.promptSnapshot) return true
    const revision = (detailRevisions.get(id) ?? 0) + 1
    detailRevisions.set(id, revision)
    state.detailLoading[id] = true
    state.detailError[id] = ''
    try {
      const detail = await getScenarioTemplateRequest(id)
      if (detailRevisions.get(id) !== revision) return false
      mergeTemplate(detail)
      return true
    } catch (error) {
      if (detailRevisions.get(id) === revision) state.detailError[id] = error instanceof Error ? error.message : '模板详情加载失败，请重试。'
      return false
    } finally {
      if (detailRevisions.get(id) === revision) state.detailLoading[id] = false
    }
  }

  async function loadTemplateVersions(id: string, query: ScenarioTemplateVersionListQuery = {}): Promise<void> {
    const versionState = ensureVersionState(id)
    const revisions = versionRevisions.get(id)!
    const revision = ++revisions.list
    versionState.loading = true
    versionState.error = ''
    try {
      const result = await listScenarioTemplateVersionsRequest(id, { page: query.page ?? versionState.page, pageSize: query.pageSize ?? versionState.pageSize })
      if (revision !== revisions.list) return
      versionState.items = result.items
      versionState.page = result.page
      versionState.pageSize = result.pageSize
      versionState.total = result.total
    } catch (error) {
      if (revision === revisions.list) versionState.error = error instanceof Error ? error.message : '版本历史加载失败，请重试。'
    } finally {
      if (revision === revisions.list) versionState.loading = false
    }
  }

  async function loadTemplateVersion(id: string, version: number): Promise<void> {
    const versionState = ensureVersionState(id)
    const revisions = versionRevisions.get(id)!
    const revision = ++revisions.detail
    versionState.detailLoading = true
    versionState.detailError = ''
    versionState.detail = null
    try {
      const result = await getScenarioTemplateVersionRequest(id, version)
      if (revision !== revisions.detail) return
      versionState.detail = result
    } catch (error) {
      if (revision === revisions.detail) versionState.detailError = error instanceof Error ? error.message : '版本详情加载失败，请重试。'
    } finally {
      if (revision === revisions.detail) versionState.detailLoading = false
    }
  }

  async function withAction<T>(id: string, action: () => Promise<T>): Promise<T> {
    pendingActions.value = { ...pendingActions.value, [id]: true }
    try {
      return await action()
    } finally {
      const next = { ...pendingActions.value }
      delete next[id]
      pendingActions.value = next
    }
  }

  async function createTemplate(input: ScenarioTemplateFormInput): Promise<ScenarioTemplateResource> {
    return mergeTemplate(await createScenarioTemplateRequest(input))
  }

  async function updateTemplate(id: string, input: ScenarioTemplateFormInput): Promise<ScenarioTemplateResource> {
    const template = findTemplate(id)
    if (!template) throw new Error('场景模板不存在，请刷新后重试。')
    return withAction(id, async () => mergeTemplate(await updateScenarioTemplateRequest(id, { ...input, lockVersion: template.lockVersion })))
  }

  async function reviewTemplate(id: string, input: Omit<ScenarioTemplateReviewInput, 'lockVersion'>): Promise<ScenarioTemplateResource> {
    const template = findTemplate(id)
    if (!template) throw new Error('场景模板不存在，请刷新后重试。')
    return withAction(id, async () => mergeTemplate(await reviewScenarioTemplateRequest(id, { ...input, lockVersion: template.lockVersion })))
  }

  async function setEnabled(id: string, enabled: boolean): Promise<ScenarioTemplateResource> {
    const template = findTemplate(id)
    if (!template) throw new Error('场景模板不存在，请刷新后重试。')
    return withAction(id, async () => mergeTemplate(await setScenarioTemplateEnabledRequest(id, { published: enabled, lockVersion: template.lockVersion })))
  }

  async function setPublication(id: string, published: boolean): Promise<ScenarioTemplateResource> {
    const template = findTemplate(id)
    if (!template) throw new Error('场景模板不存在，请刷新后重试。')
    return withAction(id, async () => mergeTemplate(await setScenarioTemplatePublicationRequest(id, { published, lockVersion: template.lockVersion })))
  }

  async function removeTemplate(id: string): Promise<void> {
    const template = findTemplate(id)
    if (!template) throw new Error('场景模板不存在，请刷新后重试。')
    await withAction(id, () => deleteScenarioTemplateRequest(id, template.lockVersion))
    state.items = state.items.filter((item) => item.id !== id)
  }

  return {
    createTemplate,
    findTemplate,
    loadFormOptions,
    loadTemplateDetail,
    loadTemplates,
    pendingActions,
    removeTemplate,
    reviewTemplate,
    setEnabled,
    setPublication,
    state,
    updateTemplate,
    loadTemplateVersion,
    loadTemplateVersions,
    versionStates,
  }
})

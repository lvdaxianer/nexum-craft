import { reactive, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import {
  addSkillToPersonalLibraryRequest,
  createModelRequest,
  cancelGlobalSkillResourceRequest,
  deleteMcpResourceRequest,
  deleteModelRequest,
  deleteSkillResourceRequest,
  listMcpResourcesRequest,
  listModelsRequest,
  listPersonalSkillsRequest,
  listSkillResourcesRequest,
  listSkillVersionsRequest,
  probeModelRequest,
  reviewSkillResourceRequest,
  reviewSkillVersionRequest,
  reviewMcpResourceRequest,
  referenceGlobalSkillResourceRequest,
  setCurrentSkillVersionRequest,
  setModelEnabledRequest,
  setMcpResourceEnabledRequest,
  setSkillResourceEnabledRequest,
  setSkillResourcePublicationRequest,
  removeSkillFromPersonalLibraryRequest,
  updateModelRequest,
  uploadSkillResourceRequest,
  uploadPersonalSkillResourceRequest,
  uploadMcpResourceRequest,
} from '../api'
import { modelFixtures } from '@/mock/fixtures/marketplace.fixture'
import type { SkillEnabledInput, SkillGlobalReferenceInput, SkillListQuery, SkillPublicationInput, SkillResource, SkillReviewInput, SkillReviewTab, SkillUploadInput, SkillVersion } from '../skill.types'
import type { McpEnabledInput, McpListQuery, McpResource, McpReviewInput } from '../mcp.types'
import { translate } from '@/i18n'

export type MarketplaceTab = 'skill' | 'mcp' | 'model'

export interface ModelRecord {
  id: string
  name: string
  provider: ModelServiceSource
  accessUrl: string
  apiKeyConfigured?: boolean
  apiKeyMasked?: string
  model: string
  type: ModelType
  contextWindow: number
  maxOutputTokens: number
  capabilities: ModelCapability[]
  description: string
  enabled: boolean
  probeStatus?: ModelProbeStatus | null
  probeLatencyMs?: number | null
  probeAt?: string | null
  probeMessage?: string | null
  probedCapabilities?: ModelCapability[]
}

export type ModelType = 'text-generation' | 'multimodal'
export type ModelProbeStatus = 'success' | 'auth-failed' | 'model-not-found' | 'unreachable' | 'timeout' | 'unsupported' | 'failed'
export type ModelServiceSource = 'company-gateway' | 'private-inference-node' | 'local-model-service' | 'openai-compatible-gateway'
export type ModelCapability = 'text-input' | 'code-generation' | 'code-completion' | 'code-analysis' | 'reasoning' | 'long-context' | 'image-input' | 'image-understanding' | 'tool-calling' | 'function-calling' | 'streaming'

export interface ModelFormValues {
  name: string
  provider: ModelServiceSource
  accessUrl: string
  apiKey: string
  model: string
  type: ModelType
  contextWindow: number | null
  maxOutputTokens: number | null
  capabilities: ModelCapability[]
  description: string
  enabled: boolean
}

export const MODEL_TYPE_LABELS: Record<ModelType, string> = {
  get 'text-generation'() { return translate('mk.typeText') },
  get multimodal() { return translate('mk.typeMultimodal') },
}

export const MODEL_SERVICE_SOURCE_LABELS: Record<ModelServiceSource, string> = {
  get 'company-gateway'() { return translate('mk.sourceCompany') },
  get 'private-inference-node'() { return translate('mk.sourcePrivate') },
  get 'local-model-service'() { return translate('mk.sourceLocal') },
  get 'openai-compatible-gateway'() { return translate('mk.sourceOpenAI') },
}

export const MODEL_CAPABILITY_LABELS: Record<ModelCapability, string> = {
  get 'text-input'() { return translate('mk.capTextInput') },
  get 'code-generation'() { return translate('mk.capCodeGen') },
  get 'code-completion'() { return translate('mk.capCodeCompletion') },
  get 'code-analysis'() { return translate('mk.capCodeAnalysis') },
  get reasoning() { return translate('mk.capReasoning') },
  get 'long-context'() { return translate('mk.capLongContext') },
  get 'image-input'() { return translate('mk.capImageInput') },
  get 'image-understanding'() { return translate('mk.capImageUnderstanding') },
  get 'tool-calling'() { return translate('mk.capToolCalling') },
  get 'function-calling'() { return translate('mk.capFunctionCalling') },
  get streaming() { return translate('mk.capStreaming') },
}

interface SkillVersionState {
  items: SkillVersion[]
  page: number
  pageSize: number
  total: number
  loading: boolean
  error: string
}

const MODEL_CONTEXT_MIN = 1
const MODEL_OUTPUT_MIN = 1

/**
 * 规范化模型表单数据。
 *
 * @param values - 模型表单数据
 * @returns 可写入 store 的模型字段
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function normalizeModelValues(values: ModelFormValues): ModelFormValues {
  return {
    ...values,
    name: values.name.trim(),
    provider: values.provider,
    accessUrl: values.accessUrl.trim(),
    apiKey: values.apiKey,
    model: values.model.trim(),
    description: values.description.trim(),
    capabilities: [...values.capabilities],
  }
}

/**
 * 校验模型字段和模型标识唯一性。
 *
 * @param models - 当前模型列表
 * @param values - 待校验的模型数据
 * @param currentId - 编辑时需要排除的模型 ID
 * @returns 无返回值，校验失败时抛出业务错误
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
function validateModelValues(models: ModelRecord[], values: ModelFormValues, currentId?: string): void {
  if (!values.name || !values.provider || !values.accessUrl || !values.model) throw new Error(translate('mk.modelFieldsRequired'))
  if (typeof values.contextWindow !== 'number' || values.contextWindow < MODEL_CONTEXT_MIN) throw new Error(translate('mk.contextPositive'))
  if (typeof values.maxOutputTokens !== 'number' || values.maxOutputTokens < MODEL_OUTPUT_MIN) throw new Error(translate('mk.maxOutputPositive'))
  if (values.maxOutputTokens > values.contextWindow) throw new Error(translate('mk.maxOutputExceeds'))
  const duplicate = models.some((model) => model.id !== currentId && model.model.toLowerCase() === values.model.toLowerCase())
  if (duplicate) throw new Error(translate('mk.modelExists'))
}

/**
 * 按逻辑 Skill ID 选择列表代表版本。
 *
 * @param items - 接口返回的 Skill 记录
 * @param tab - 当前审核 Tab
 * @returns 去重后的代表版本列表
 */
function selectRepresentativeSkills(items: SkillResource[], tab: SkillReviewTab): SkillResource[] {
  const representatives = new Map<string, SkillResource>()
  for (const item of items) {
    const previous = representatives.get(item.id)
    if (!previous) {
      representatives.set(item.id, item)
      continue
    }
    const preferCurrent = tab === 'REVIEWED' && item.current && !previous.current
    const sameCurrentStateAndNewer = item.current === previous.current && item.version > previous.version
    const preferNewerPending = tab === 'PENDING' && item.version > previous.version
    if (preferCurrent || sameCurrentStateAndNewer || preferNewerPending) representatives.set(item.id, item)
  }
  return [...representatives.values()]
}

export const useMarketplaceStore = defineStore('marketplace', () => {
  const skillTabs = reactive<Record<'reviewed' | 'pending', { items: SkillResource[]; page: number; pageSize: number; total: number; loading: boolean; error: string }>>({
    reviewed: { items: [], page: 1, pageSize: 20, total: 0, loading: false, error: '' },
    pending: { items: [], page: 1, pageSize: 20, total: 0, loading: false, error: '' },
  })
  const skillPendingActions = shallowRef<Record<string, boolean>>({})
  const personalSkills = shallowRef<SkillResource[]>([])
  const personalSkillsLoading = shallowRef(false)
  const personalSkillsError = shallowRef('')
  const personalUploadPending = shallowRef(false)
  const personalSyncState = shallowRef<'unknown' | 'synced' | 'stale'>('unknown')
  const personalSkillVersion = shallowRef(0)
  const skillVersions = reactive<Record<string, SkillVersionState>>({})
  const mcpState = shallowRef<McpResource[]>([])
  const mcpLoading = shallowRef(false)
  const mcpError = shallowRef('')
  const mcpPendingActions = shallowRef<Record<string, boolean>>({})
  const mcpUploadPending = shallowRef(false)
  const modelState = shallowRef<ModelRecord[]>(isHttpApiMode ? [] : [...modelFixtures])
  const modelLoading = shallowRef(false)
  const modelError = shallowRef('')
  let modelRevision = 0
  let personalSkillsRevision = 0
  let mcpRevision = 0
  const skillRevision: Record<'reviewed' | 'pending', number> = { reviewed: 0, pending: 0 }

  function tabKey(tab: SkillReviewTab): 'reviewed' | 'pending' {
    return tab === 'PENDING' ? 'pending' : 'reviewed'
  }

  function findSkill(id: string): SkillResource | undefined {
    return [...skillTabs.reviewed.items, ...skillTabs.pending.items].find((skill) => skill.id === id)
  }

  function findPersonalSkill(id: string): SkillResource | undefined {
    return personalSkills.value.find((skill) => skill.id === id)
  }

  function isSkillInPersonalLibrary(id: string): boolean {
    return Boolean(findPersonalSkill(id))
  }

  async function loadPersonalSkills(): Promise<void> {
    const revision = ++personalSkillsRevision
    personalSkillsLoading.value = true
    personalSkillsError.value = ''
    try {
      const result = await listPersonalSkillsRequest()
      if (revision === personalSkillsRevision) personalSkills.value = result
    } catch (error) {
      if (revision === personalSkillsRevision) {
        personalSkillsError.value = error instanceof Error ? error.message : translate('mk.personalSkillsLoadFailed')
      }
    } finally {
      if (revision === personalSkillsRevision) personalSkillsLoading.value = false
    }
  }

  function setSkillRecord(record: SkillResource): void {
    for (const tab of [skillTabs.reviewed, skillTabs.pending]) {
      tab.items = tab.items.filter((skill) => skill.id !== record.id)
    }
    const key = record.reviewStatus === 'PENDING' ? 'pending' : 'reviewed'
    skillTabs[key].items = [record, ...skillTabs[key].items]
    skillTabs[key].total += 1
  }

  function removeSkillRecord(id: string): void {
    for (const tab of [skillTabs.reviewed, skillTabs.pending]) {
      const previousLength = tab.items.length
      tab.items = tab.items.filter((skill) => skill.id !== id)
      if (tab.items.length !== previousLength) tab.total = Math.max(0, tab.total - 1)
    }
  }

  async function loadSkills(tab: SkillReviewTab, query: Omit<SkillListQuery, 'reviewStatus'> = {}): Promise<void> {
    const key = tabKey(tab)
    const state = skillTabs[key]
    const revision = ++skillRevision[key]
    state.loading = true
    state.error = ''
    try {
      const result = await listSkillResourcesRequest({ ...query, reviewStatus: tab, page: query.page ?? state.page, pageSize: query.pageSize ?? state.pageSize })
      if (revision !== skillRevision[key]) return
      const items = selectRepresentativeSkills(result.items, tab)
      const duplicateCount = result.items.length - items.length
      const logicalTotal = duplicateCount > 0 && result.items.length < result.pageSize
        ? Math.max(items.length, result.total - duplicateCount)
        : result.total
      state.items = items
      state.page = result.page
      state.pageSize = result.pageSize
      state.total = logicalTotal
    } catch (error) {
      if (revision === skillRevision[key]) state.error = error instanceof Error ? error.message : translate('mk.skillLoadFailed')
    } finally {
      if (revision === skillRevision[key]) state.loading = false
    }
  }

  async function withSkillAction<T>(id: string, action: () => Promise<T>): Promise<T> {
    skillPendingActions.value = { ...skillPendingActions.value, [id]: true }
    try {
      return await action()
    } finally {
      const next = { ...skillPendingActions.value }
      delete next[id]
      skillPendingActions.value = next
    }
  }

  /**
   * 按稳定 ID 将多个 Skill 资源合并进列表：同 ID 记录被替换且不重复计数；
   * 替换发生在跨审核状态 Tab 时，同步扣减原 Tab 的 total，保证 total 与 items 一致。
   *
   * @param records - 上传返回的 Skill 资源
   */
  function mergeSkillRecords(records: SkillResource[]): void {
    for (const record of records) {
      let removedFrom: 'reviewed' | 'pending' | null = null
      for (const key of ['reviewed', 'pending'] as const) {
        const tab = skillTabs[key]
        const previousLength = tab.items.length
        tab.items = tab.items.filter((skill) => skill.id !== record.id)
        if (tab.items.length !== previousLength) removedFrom = key
      }
      const key = record.reviewStatus === 'PENDING' ? 'pending' : 'reviewed'
      skillTabs[key].items = [record, ...skillTabs[key].items]
      if (removedFrom === key) continue
      if (removedFrom) skillTabs[removedFrom].total = Math.max(0, skillTabs[removedFrom].total - 1)
      skillTabs[key].total += 1
    }
  }

  async function uploadSkill(input: SkillUploadInput): Promise<SkillResource[]> {
    const records = await uploadSkillResourceRequest(input)
    mergeSkillRecords(records)
    return records
  }

  async function uploadPersonalSkill(input: SkillUploadInput): Promise<SkillResource[]> {
    if (personalUploadPending.value) throw new Error(translate('mk.personalUploadPending'))
    personalUploadPending.value = true
    try {
      const records = await uploadPersonalSkillResourceRequest(input)
      personalSkills.value = [...records, ...personalSkills.value.filter((item) => !records.some((record) => record.id === item.id))]
      if (records.length) advancePersonalSkillVersion()
      return records
    } finally {
      personalUploadPending.value = false
    }
  }

  async function addSkillToPersonalLibrary(id: string): Promise<void> {
    const skill = findSkill(id)
    if (!skill) throw new Error(translate('mk.skillNotFound'))
    await withSkillAction(id, () => addSkillToPersonalLibraryRequest(id))
    personalSkills.value = [{ ...skill, personal: false }, ...personalSkills.value.filter((item) => item.id !== id)]
    advancePersonalSkillVersion()
  }

  async function removeSkillFromPersonalLibrary(id: string): Promise<void> {
    if (!findPersonalSkill(id)) throw new Error(translate('mk.skillNotFound'))
    await withSkillAction(id, () => removeSkillFromPersonalLibraryRequest(id))
    personalSkills.value = personalSkills.value.filter((item) => item.id !== id)
    advancePersonalSkillVersion()
  }

  /**
   * 记录服务端确认的当前用户 Skill 版本。
   *
   * @param version 服务端返回的用户版本
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-27
   */
  function setPersonalSkillVersion(version: number): void {
    if (Number.isInteger(version) && version > 0) personalSkillVersion.value = version
  }

  /**
   * 在个人 Skill 成功变更后推进本地版本，避免重复使用旧会话确认状态。
   *
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-27
   */
  function advancePersonalSkillVersion(): void {
    personalSkillVersion.value = Math.max(1, personalSkillVersion.value + 1)
    personalSyncState.value = 'stale'
  }

  function markPersonalSkillsSynced(version?: number): void {
    if (version !== undefined) setPersonalSkillVersion(version)
    personalSyncState.value = 'synced'
  }

  async function reviewSkill(id: string, input: SkillReviewInput): Promise<SkillResource> {
    const record = await withSkillAction(id, () => reviewSkillResourceRequest(id, input))
    removeSkillRecord(id)
    setSkillRecord(record)
    return record
  }

  async function reviewSkillVersion(id: string, version: number, input: SkillReviewInput): Promise<SkillVersion> {
    const result = await withSkillAction(id, () => reviewSkillVersionRequest(id, version, input))
    await Promise.all([loadSkills('REVIEWED'), loadSkills('PENDING'), loadSkillVersions(id)])
    return result
  }

  async function loadSkillVersions(id: string): Promise<void> {
    if (!skillVersions[id]) skillVersions[id] = { items: [], page: 1, pageSize: 20, total: 0, loading: false, error: '' }
    const state = skillVersions[id]
    state.loading = true
    state.error = ''
    try {
      const result = await listSkillVersionsRequest(id, { page: state.page, pageSize: state.pageSize })
      state.items = result.items
      state.page = result.page
      state.pageSize = result.pageSize
      state.total = result.total
    } catch (error) {
      state.error = error instanceof Error ? error.message : translate('mk.skillVersionsLoadFailed')
    } finally {
      state.loading = false
    }
  }

  async function setSkillCurrentVersion(id: string, version: number, resourceVersion: number): Promise<SkillResource> {
    const record = await withSkillAction(id, () => setCurrentSkillVersionRequest(id, version, { version: resourceVersion }))
    removeSkillRecord(id)
    setSkillRecord(record)
    await loadSkillVersions(id)
    return record
  }

  async function setSkillEnabled(id: string, input: SkillEnabledInput): Promise<SkillResource> {
    const record = await withSkillAction(id, () => setSkillResourceEnabledRequest(id, input))
    removeSkillRecord(id)
    setSkillRecord(record)
    return record
  }

  async function setSkillPublication(id: string, input: SkillPublicationInput): Promise<SkillResource> {
    const record = await withSkillAction(id, () => setSkillResourcePublicationRequest(id, input))
    removeSkillRecord(id)
    setSkillRecord(record)
    return record
  }

  /**
   * 引用 Skill 到 Runtime Global Registry。
   *
   * @param id Skill 资源标识
   * @param input 资源锁版本
   * @returns 更新后的 Skill 资源
   */
  async function referenceSkillGlobally(id: string, input: SkillGlobalReferenceInput): Promise<SkillResource> {
    const record = await withSkillAction(id, () => referenceGlobalSkillResourceRequest(id, input))
    removeSkillRecord(id)
    setSkillRecord(record)
    return record
  }

  /**
   * 取消 Skill 的 Runtime Global Registry 引用。
   *
   * @param id Skill 资源标识
   * @param version 资源锁版本
   * @returns 更新后的 Skill 资源
   */
  async function cancelSkillGlobalReference(id: string, version: number): Promise<SkillResource> {
    const record = await withSkillAction(id, () => cancelGlobalSkillResourceRequest(id, version))
    removeSkillRecord(id)
    setSkillRecord(record)
    return record
  }

  async function removeSkill(id: string): Promise<void> {
    const record = findSkill(id)
    if (!record) throw new Error(translate('mk.skillNotFound'))
    await withSkillAction(id, () => deleteSkillResourceRequest(id, record.resourceLockVersion ?? record.lockVersion))
    removeSkillRecord(id)
  }

  function findMcp(id: string): McpResource | undefined {
    return mcpState.value.find((mcp) => mcp.id === id)
  }

  function mergeMcpRecord(record: McpResource): void {
    const existing = mcpState.value.some((mcp) => mcp.id === record.id)
    mcpState.value = existing
      ? mcpState.value.map((mcp) => mcp.id === record.id ? record : mcp)
      : [record, ...mcpState.value]
  }

  async function loadMcps(query: McpListQuery = {}): Promise<void> {
    const revision = ++mcpRevision
    mcpLoading.value = true
    mcpError.value = ''
    try {
      const result = await listMcpResourcesRequest(query)
      if (revision === mcpRevision) mcpState.value = result.items
    } catch (error) {
      if (revision === mcpRevision) mcpError.value = error instanceof Error ? error.message : translate('mk.mcpLoadFailed')
    } finally {
      if (revision === mcpRevision) mcpLoading.value = false
    }
  }

  async function withMcpAction<T>(id: string, action: () => Promise<T>): Promise<T> {
    if (mcpPendingActions.value[id]) throw new Error(translate('mk.mcpActionPending'))
    mcpPendingActions.value = { ...mcpPendingActions.value, [id]: true }
    try {
      return await action()
    } finally {
      const next = { ...mcpPendingActions.value }
      delete next[id]
      mcpPendingActions.value = next
    }
  }

  async function uploadMcp(file: File): Promise<McpResource> {
    if (mcpUploadPending.value) throw new Error(translate('mk.mcpUploadPending'))
    mcpUploadPending.value = true
    try {
      const record = await uploadMcpResourceRequest(file)
      mergeMcpRecord(record)
      return record
    } finally {
      mcpUploadPending.value = false
    }
  }

  async function reviewMcp(id: string, input: McpReviewInput): Promise<McpResource> {
    const target = findMcp(id)
    if (!target) throw new Error(translate('mk.mcpNotFound'))
    const record = await withMcpAction(id, () => reviewMcpResourceRequest(id, input))
    mergeMcpRecord(record)
    return record
  }

  async function setMcpEnabled(id: string, input: McpEnabledInput): Promise<McpResource> {
    const target = findMcp(id)
    if (!target) throw new Error(translate('mk.mcpNotFound'))
    const record = await withMcpAction(id, () => setMcpResourceEnabledRequest(id, input))
    mergeMcpRecord(record)
    return record
  }

  async function removeMcp(id: string): Promise<void> {
    const target = findMcp(id)
    if (!target) throw new Error(translate('mk.mcpNotFound'))
    await withMcpAction(id, () => deleteMcpResourceRequest(id, target.resourceLockVersion))
    mcpState.value = mcpState.value.filter((mcp) => mcp.id !== id)
  }

  async function loadModels(): Promise<void> {
    const revision = modelRevision
    modelLoading.value = true
    modelError.value = ''
    try {
      const result = await listModelsRequest()
      if (revision === modelRevision) modelState.value = result.items
    } catch (error) {
      modelError.value = error instanceof Error ? error.message : translate('pj.modelLoadFailed')
    } finally {
      modelLoading.value = false
    }
  }

  async function setModelEnabled(id: string, enabled: boolean): Promise<ModelRecord> {
    const target = modelState.value.find((model) => model.id === id)
    if (!target) throw new Error(translate('mk.modelNotFound'))
    modelRevision += 1
    const updated = await setModelEnabledRequest(id, enabled)
    modelState.value = modelState.value.map((model) => model.id === id ? updated : model)
    return updated
  }

  /**
   * 探测模型连接并刷新卡片上的状态与耗时。
   *
   * @param id - 模型 ID
   * @returns 后端返回的探测结果
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  async function probeModel(id: string): Promise<ModelRecord> {
    if (!findModel(id)) throw new Error(translate('mk.modelNotFound'))
    const probed = await probeModelRequest(id)
    modelState.value = modelState.value.map((model) => model.id === id ? probed : model)
    return probed
  }

  /**
   * 按 ID 查找模型。
   *
   * @param id - 模型 ID
   * @returns 当前模型或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  function findModel(id: string): ModelRecord | undefined {
    return modelState.value.find((model) => model.id === id)
  }

  /**
   * 创建模型。
   *
   * @param values - 模型表单数据
   * @returns 已创建的模型记录
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  async function createModel(values: ModelFormValues): Promise<ModelRecord> {
    const normalized = normalizeModelValues(values)
    validateModelValues(modelState.value, normalized)
    modelRevision += 1
    const record = await createModelRequest(normalized)
    modelState.value = [...modelState.value, record]
    return record
  }

  /**
   * 更新模型。
   *
   * @param id - 模型 ID
   * @param values - 模型表单数据
   * @returns 更新后的模型记录
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  async function updateModel(id: string, values: ModelFormValues): Promise<ModelRecord> {
    const current = findModel(id)
    if (!current) throw new Error(translate('mk.modelNotFound'))
    const normalized = normalizeModelValues(values)
    validateModelValues(modelState.value, normalized, id)
    modelRevision += 1
    const updated = await updateModelRequest(id, normalized)
    modelState.value = modelState.value.map((model) => model.id === id ? updated : model)
    return updated
  }

  /**
   * 删除模型。
   *
   * @param id - 模型 ID
   * @returns 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-03
   */
  async function removeModel(id: string): Promise<void> {
    const target = findModel(id)
    if (!target) throw new Error(translate('mk.modelNotFound'))
    modelRevision += 1
    await deleteModelRequest(id)
    modelState.value = modelState.value.filter((model) => model.id !== id)
  }

  return { addSkillToPersonalLibrary, advancePersonalSkillVersion, cancelSkillGlobalReference, createModel, findMcp, findModel, findPersonalSkill, findSkill, isSkillInPersonalLibrary, loadMcps, loadModels, loadPersonalSkills, loadSkillVersions, loadSkills, markPersonalSkillsSynced, mcpError, mcpLoading, mcpPendingActions, mcpState, mcpUploadPending, modelError, modelLoading, modelState, personalSkillVersion, personalSkills, personalSkillsError, personalSkillsLoading, personalSyncState, personalUploadPending, probeModel, referenceSkillGlobally, removeMcp, removeModel, removeSkill, removeSkillFromPersonalLibrary, reviewMcp, reviewSkill, reviewSkillVersion, setMcpEnabled, setPersonalSkillVersion, setModelEnabled, setSkillCurrentVersion, setSkillEnabled, setSkillPublication, skillPendingActions, skillTabs, skillVersions, updateModel, uploadMcp, uploadPersonalSkill, uploadSkill }
})

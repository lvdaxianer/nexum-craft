import { reactive, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import {
  createPromptResourceRequest,
  deletePromptResourceRequest,
  getPromptVersionRequest,
  listPromptResourcesRequest,
  listPromptVersionsRequest,
  reviewPromptResourceRequest,
  setPromptResourceEnabledRequest,
  setPromptResourcePublicationRequest,
  updatePromptResourceRequest,
} from '../prompt-api'
import type { PromptFormInput, PromptListQuery, PromptResource, PromptReviewInput, PromptLifecycleInput, PromptVersionDetail, PromptVersionListQuery, PromptVersionSummary } from '../prompt.types'
import { translate } from '@/i18n'

interface PromptVersionState {
  items: PromptVersionSummary[]
  page: number
  pageSize: number
  total: number
  loading: boolean
  error: string
  detail: PromptVersionDetail | null
  detailLoading: boolean
  detailError: string
}

function createPromptVersionState(): PromptVersionState {
  return { items: [], page: 1, pageSize: 20, total: 0, loading: false, error: '', detail: null, detailLoading: false, detailError: '' }
}

export const usePromptStore = defineStore('prompt-marketplace', () => {
  const state = reactive({
    items: [] as PromptResource[],
    page: 1,
    pageSize: 20,
    total: 0,
    loading: false,
    error: '',
  })
  const pendingActions = shallowRef<Record<string, boolean>>({})
  const versionStates = reactive<Record<string, PromptVersionState>>({})
  let revision = 0
  const versionRevisions = new Map<string, { list: number; detail: number }>()

  function ensureVersionState(id: string): PromptVersionState {
    if (!versionStates[id]) versionStates[id] = createPromptVersionState()
    if (!versionRevisions.has(id)) versionRevisions.set(id, { list: 0, detail: 0 })
    return versionStates[id]
  }

  function findPrompt(id: string): PromptResource | undefined {
    return state.items.find((prompt) => prompt.id === id)
  }

  async function loadPrompts(query: PromptListQuery = {}): Promise<void> {
    const currentRevision = ++revision
    state.loading = true
    state.error = ''
    try {
      const result = await listPromptResourcesRequest({ ...query, page: query.page ?? state.page, pageSize: query.pageSize ?? state.pageSize })
      if (currentRevision !== revision) return
      state.items = result.items
      state.page = result.page
      state.pageSize = result.pageSize
      state.total = result.total
    } catch (error) {
      if (currentRevision === revision) state.error = error instanceof Error ? error.message : translate('mk.promptLoadFailed')
    } finally {
      if (currentRevision === revision) state.loading = false
    }
  }

  async function loadPromptVersions(id: string, query: PromptVersionListQuery = {}): Promise<void> {
    const state = ensureVersionState(id)
    const revisions = versionRevisions.get(id)!
    const currentRevision = ++revisions.list
    state.loading = true
    state.error = ''
    try {
      const result = await listPromptVersionsRequest(id, { page: query.page ?? state.page, pageSize: query.pageSize ?? state.pageSize })
      if (currentRevision !== revisions.list) return
      state.items = result.items
      state.page = result.page
      state.pageSize = result.pageSize
      state.total = result.total
    } catch (error) {
      if (currentRevision === revisions.list) state.error = error instanceof Error ? error.message : translate('mk.versionHistoryLoadFailed')
    } finally {
      if (currentRevision === revisions.list) state.loading = false
    }
  }

  async function loadPromptVersion(id: string, version: number): Promise<void> {
    const state = ensureVersionState(id)
    const revisions = versionRevisions.get(id)!
    const currentRevision = ++revisions.detail
    state.detailLoading = true
    state.detailError = ''
    state.detail = null
    try {
      const result = await getPromptVersionRequest(id, version)
      if (currentRevision !== revisions.detail) return
      state.detail = result
    } catch (error) {
      if (currentRevision === revisions.detail) state.detailError = error instanceof Error ? error.message : translate('mk.versionDetailLoadFailed')
    } finally {
      if (currentRevision === revisions.detail) state.detailLoading = false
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

  function replace(record: PromptResource): PromptResource {
    const index = state.items.findIndex((prompt) => prompt.id === record.id)
    state.items = index < 0 ? [record, ...state.items] : state.items.map((prompt) => prompt.id === record.id ? record : prompt)
    if (index < 0) state.total += 1
    return record
  }

  async function createPrompt(input: PromptFormInput): Promise<PromptResource> {
    return replace(await createPromptResourceRequest(normalizeInput(input)))
  }

  async function updatePrompt(id: string, input: PromptFormInput): Promise<PromptResource> {
    if (!findPrompt(id)) throw new Error(translate('mk.promptNotFound'))
    return replace(await updatePromptResourceRequest(id, normalizeInput(input)))
  }

  async function reviewPrompt(id: string, input: PromptReviewInput): Promise<PromptResource> {
    return replace(await withAction(id, () => reviewPromptResourceRequest(id, input)))
  }

  async function setPromptEnabled(id: string, input: PromptLifecycleInput): Promise<PromptResource> {
    return replace(await withAction(id, () => setPromptResourceEnabledRequest(id, input)))
  }

  async function setPromptPublication(id: string, input: PromptLifecycleInput): Promise<PromptResource> {
    return replace(await withAction(id, () => setPromptResourcePublicationRequest(id, input)))
  }

  async function removePrompt(id: string): Promise<void> {
    const prompt = findPrompt(id)
    if (!prompt) throw new Error(translate('mk.promptNotFound'))
    await withAction(id, () => deletePromptResourceRequest(id, prompt.lockVersion))
    const index = state.items.findIndex((item) => item.id === id)
    if (index >= 0) {
      state.items = state.items.filter((item) => item.id !== id)
      state.total = Math.max(0, state.total - 1)
    }
  }

  function normalizeInput(input: PromptFormInput): PromptFormInput {
    return { ...input, name: input.name.trim(), description: input.description.trim(), content: input.content.trim(), tags: input.tags.map((tag) => tag.trim()).filter(Boolean) }
  }

  return { createPrompt, findPrompt, isHttpApiMode, loadPromptVersion, loadPromptVersions, loadPrompts, pendingActions, removePrompt, reviewPrompt, setPromptEnabled, setPromptPublication, state, updatePrompt, versionStates }
})

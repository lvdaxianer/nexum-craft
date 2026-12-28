import { computed, ref, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { ApiError } from '@/api'
import { listArticleSharesRequest, revokeArticleShareRequest, type ArticleSharePage, type ArticleShareRecord, type ArticleShareScope } from '../article-share-api'

export interface ArticleShareScopeState extends ArticleSharePage {
  loading: boolean
  error: string
  pendingRevokeId: string | null
  revision: number
}

const EMPTY_PAGE: ArticleSharePage = { items: [], page: 1, pageSize: 20, total: 0, totalPages: 0, hasNext: false }

function scopeKey(scope: ArticleShareScope): string {
  return `${scope.type}:${scope.id}`
}

function emptyState(): ArticleShareScopeState {
  return { ...EMPTY_PAGE, items: [], loading: false, error: '', pendingRevokeId: null, revision: 0 }
}

export const useArticleShareStore = defineStore('article-share', () => {
  const activeScope = shallowRef<ArticleShareScope | null>(null)
  const states = ref<Record<string, ArticleShareScopeState>>({})
  const requestSerial = ref(0)

  function ensureState(scope: ArticleShareScope): ArticleShareScopeState {
    const key = scopeKey(scope)
    if (!states.value[key]) states.value[key] = emptyState()
    return states.value[key]
  }

  function reset(): void {
    requestSerial.value += 1
    activeScope.value = null
    states.value = {}
  }

  function activate(scope: ArticleShareScope, refresh = false): ArticleShareScopeState {
    activeScope.value = { ...scope }
    const state = ensureState(scope)
    if (refresh) {
      state.items = []
      state.page = 1
      state.total = 0
      state.totalPages = 0
      state.hasNext = false
      state.error = ''
    }
    return state
  }

  async function load(scope: ArticleShareScope = activeScope.value!, page = 1): Promise<boolean> {
    if (!scope?.id) return false
    const key = scopeKey(scope)
    const state = activate(scope)
    const revision = ++requestSerial.value
    state.revision = revision
    state.loading = true
    state.error = ''
    try {
      const result = await listArticleSharesRequest(scope, { page, pageSize: state.pageSize })
      if (revision !== requestSerial.value || scopeKey(activeScope.value ?? scope) !== key) return false
      state.items = result.items
      state.page = result.page
      state.pageSize = result.pageSize
      state.total = result.total
      state.totalPages = result.totalPages
      state.hasNext = result.hasNext
      return true
    } catch (error) {
      if (revision === requestSerial.value && scopeKey(activeScope.value ?? scope) === key) {
        state.error = error instanceof ApiError || error instanceof Error ? error.message : '共享地址加载失败'
      }
      return false
    } finally {
      if (revision === requestSerial.value && scopeKey(activeScope.value ?? scope) === key) state.loading = false
    }
  }

  async function open(scope: ArticleShareScope): Promise<boolean> {
    const state = activate(scope, true)
    state.loading = false
    return load(scope, 1)
  }

  async function revoke(scope: ArticleShareScope, shareId: string): Promise<ArticleShareRecord | null> {
    const state = activate(scope)
    if (state.pendingRevokeId) return null
    state.pendingRevokeId = shareId
    state.error = ''
    try {
      const result = await revokeArticleShareRequest(scope, shareId)
      if (scopeKey(activeScope.value ?? scope) === scopeKey(scope)) {
        const index = state.items.findIndex((item) => item.id === shareId)
        if (index >= 0) state.items[index] = result
      }
      return result
    } catch (error) {
      if (scopeKey(activeScope.value ?? scope) === scopeKey(scope)) {
        state.error = error instanceof Error ? error.message : '撤销共享地址失败'
      }
      return null
    } finally {
      if (scopeKey(activeScope.value ?? scope) === scopeKey(scope)) state.pendingRevokeId = null
    }
  }

  const activeState = computed(() => activeScope.value ? ensureState(activeScope.value) : emptyState())

  return {
    activeScope,
    activeState,
    activate,
    error: computed(() => activeState.value.error),
    hasNext: computed(() => activeState.value.hasNext),
    items: computed(() => activeState.value.items),
    load,
    loading: computed(() => activeState.value.loading),
    open,
    page: computed(() => activeState.value.page),
    pageSize: computed(() => activeState.value.pageSize),
    pendingRevokeId: computed(() => activeState.value.pendingRevokeId),
    reset,
    revoke,
    total: computed(() => activeState.value.total),
    totalPages: computed(() => activeState.value.totalPages),
  }
})

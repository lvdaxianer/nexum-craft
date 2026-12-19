import { computed, onBeforeUnmount, onMounted, readonly, shallowRef } from 'vue'
import { getWorkspaceSyncStatusRequest, retryWorkspaceSyncRequest, type WorkspaceSyncScope, type WorkspaceSyncStatusRecord } from '../api'
import { translate } from '@/i18n'

const MANAGED_SCOPES: WorkspaceSyncScope[] = ['references', 'artifacts']

function emptyStatus(scopeDir: WorkspaceSyncScope): WorkspaceSyncStatusRecord {
  return { scopeDir, state: 'synced', pendingCount: 0, lastSyncedAt: null, failedCount: 0 }
}

function sameStatus(left: WorkspaceSyncStatusRecord, right: WorkspaceSyncStatusRecord): boolean {
  return left.scopeDir === right.scopeDir
    && left.state === right.state
    && left.pendingCount === right.pendingCount
    && left.lastSyncedAt === right.lastSyncedAt
    && left.failedCount === right.failedCount
}

/**
 * 管理工作区同步状态的加载、可见页面轮询和失败 scope 重试。
 * @param workspaceId 工作区稳定标识
 */
export function useWorkspaceSyncStatus(workspaceId: string) {
  const statuses = shallowRef<WorkspaceSyncStatusRecord[]>(MANAGED_SCOPES.map(emptyStatus))
  const hasLoaded = shallowRef(false)
  const isLoading = shallowRef(false)
  const isRefreshing = shallowRef(false)
  const errorMessage = shallowRef('')
  const retryingScope = shallowRef<WorkspaceSyncScope | null>(null)
  const requestSequence = shallowRef(0)
  const loadInFlight = shallowRef(false)
  const activeLoadSequence = shallowRef<number | null>(null)
  const activeRetrySequence = shallowRef<number | null>(null)
  const pollingTimer = shallowRef<number | null>(null)

  const initialLoading = computed(() => isLoading.value && !hasLoaded.value)

  function mergeStatuses(incoming: WorkspaceSyncStatusRecord[]): void {
    const incomingByScope = new Map(incoming.map((status) => [status.scopeDir, status]))
    statuses.value = MANAGED_SCOPES.map((scopeDir) => {
      const next = incomingByScope.get(scopeDir) ?? emptyStatus(scopeDir)
      const previous = statuses.value.find((status) => status.scopeDir === scopeDir)
      return previous && sameStatus(previous, next) ? previous : next
    })
  }

  async function loadStatus(): Promise<void> {
    if (loadInFlight.value || !workspaceId) return
    const sequence = requestSequence.value + 1
    requestSequence.value = sequence
    loadInFlight.value = true
    activeLoadSequence.value = sequence
    if (hasLoaded.value) isRefreshing.value = true
    else isLoading.value = true
    errorMessage.value = ''
    try {
      const incoming = await getWorkspaceSyncStatusRequest(workspaceId)
      if (requestSequence.value !== sequence) return
      mergeStatuses(incoming)
      hasLoaded.value = true
    } catch (error) {
      if (requestSequence.value === sequence) {
        errorMessage.value = error instanceof Error ? error.message : translate('ws.syncStatusLoadFailed')
      }
    } finally {
      if (activeLoadSequence.value === sequence) {
        activeLoadSequence.value = null
        loadInFlight.value = false
        isLoading.value = false
        isRefreshing.value = false
      }
    }
  }

  async function retryScope(scopeDir: WorkspaceSyncScope): Promise<void> {
    if (retryingScope.value || !workspaceId) return
    retryingScope.value = scopeDir
    errorMessage.value = ''
    const sequence = requestSequence.value + 1
    requestSequence.value = sequence
    activeRetrySequence.value = sequence
    try {
      const response = await retryWorkspaceSyncRequest(workspaceId, scopeDir)
      if (requestSequence.value !== sequence) return
      mergeStatuses([response.status])
      hasLoaded.value = true
    } catch (error) {
      if (requestSequence.value === sequence) {
        errorMessage.value = error instanceof Error ? error.message : translate('ws.syncRetryFailed')
      }
    } finally {
      if (activeRetrySequence.value === sequence) {
        activeRetrySequence.value = null
        retryingScope.value = null
      }
    }
  }

  function stopPolling(): void {
    if (pollingTimer.value === null) return
    window.clearInterval(pollingTimer.value)
    pollingTimer.value = null
  }

  function startPolling(): void {
    stopPolling()
    if (document.visibilityState === 'hidden') return
    pollingTimer.value = window.setInterval(() => { void loadStatus() }, 10_000)
  }

  function handleVisibilityChange(): void {
    if (document.visibilityState === 'hidden') {
      stopPolling()
      return
    }
    void loadStatus()
    startPolling()
  }

  onMounted(() => {
    document.addEventListener('visibilitychange', handleVisibilityChange)
    void loadStatus()
    startPolling()
  })

  onBeforeUnmount(() => {
    stopPolling()
    document.removeEventListener('visibilitychange', handleVisibilityChange)
  })

  return {
    statuses: readonly(statuses),
    initialLoading,
    isRefreshing: readonly(isRefreshing),
    errorMessage: readonly(errorMessage),
    retryingScope: readonly(retryingScope),
    loadStatus,
    retryScope,
  }
}

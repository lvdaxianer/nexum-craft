import { computed, ref } from 'vue'
import {
  createWorkspaceVersionRequest,
  deleteWorkspaceVersionRequest,
  listWorkspaceVersionsRequest,
  restoreWorkspaceVersionRequest,
  type WorkspaceSyncScope,
  type WorkspaceVersionCreateInput,
  type WorkspaceVersionListResponse,
  type WorkspaceVersionRestoreInput,
  type WorkspaceVersionRestoreResponse,
  type WorkspaceVersionSummary,
} from '../api'
import { translate } from '@/i18n'

const EMPTY_PAGE: WorkspaceVersionListResponse = {
  items: [],
  page: 0,
  size: 20,
  totalElements: 0,
  totalPages: 0,
}

/** 管理版本时间线的加载、分页和破坏性操作状态。 */
export function useWorkspaceVersions(workspaceId: string, initialScope: WorkspaceSyncScope = 'references') {
  const scopeDir = ref<WorkspaceSyncScope>(initialScope)
  const page = ref(0)
  const pageSize = ref(20)
  const response = ref<WorkspaceVersionListResponse>({ ...EMPTY_PAGE })
  const isLoading = ref(false)
  const errorMessage = ref('')
  const operation = ref<'create' | 'delete' | 'restore' | null>(null)
  const operationVersionId = ref<string | null>(null)
  let loadSequence = 0

  const versions = computed(() => response.value.items)
  const latestVersion = computed(() => versions.value.find((version) => version.kind === 'manual') || versions.value[0] || null)

  async function load(nextPage = page.value) {
    const sequence = ++loadSequence
    isLoading.value = true
    errorMessage.value = ''
    try {
      const next = await listWorkspaceVersionsRequest(workspaceId, scopeDir.value, nextPage, pageSize.value)
      if (sequence !== loadSequence) return
      response.value = next
      page.value = next.page
      pageSize.value = next.size
    } catch (error) {
      if (sequence !== loadSequence) return
      errorMessage.value = error instanceof Error ? error.message : translate('ws.versionsLoadFailed')
    } finally {
      if (sequence === loadSequence) isLoading.value = false
    }
  }

  async function changeScope(nextScope: WorkspaceSyncScope) {
    if (scopeDir.value === nextScope) return
    scopeDir.value = nextScope
    page.value = 0
    await load(0)
  }

  async function create(input: WorkspaceVersionCreateInput): Promise<WorkspaceVersionSummary> {
    operation.value = 'create'
    errorMessage.value = ''
    try {
      const created = await createWorkspaceVersionRequest(workspaceId, input)
      await load(0)
      return created
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : translate('ws.versionCreateFailed')
      throw error
    } finally {
      operation.value = null
    }
  }

  async function remove(versionId: string) {
    operation.value = 'delete'
    operationVersionId.value = versionId
    errorMessage.value = ''
    try {
      await deleteWorkspaceVersionRequest(workspaceId, versionId)
      await load(page.value)
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : translate('ws.versionDeleteFailed')
      throw error
    } finally {
      operation.value = null
      operationVersionId.value = null
    }
  }

  async function restore(versionId: string, input: WorkspaceVersionRestoreInput): Promise<WorkspaceVersionRestoreResponse> {
    operation.value = 'restore'
    operationVersionId.value = versionId
    errorMessage.value = ''
    try {
      const restored = await restoreWorkspaceVersionRequest(workspaceId, versionId, input)
      await load(page.value)
      return restored
    } catch (error) {
      errorMessage.value = error instanceof Error ? error.message : translate('ws.versionRestoreFailed')
      throw error
    } finally {
      operation.value = null
      operationVersionId.value = null
    }
  }

  return {
    scopeDir,
    page,
    pageSize,
    response,
    versions,
    latestVersion,
    isLoading,
    errorMessage,
    operation,
    operationVersionId,
    load,
    changeScope,
    create,
    remove,
    restore,
  }
}

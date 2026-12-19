import { onBeforeUnmount, ref, watch, type Ref } from 'vue'
import {
  getWorkspaceDiffFileRequest,
  getWorkspaceDiffRequest,
  type WorkspaceDiffContentResponse,
  type WorkspaceDiffListResponse,
  type WorkspaceDiffQuery,
  type WorkspaceSyncScope,
  type WorkspaceVersionRef,
} from '../api'
import { translate } from '@/i18n'

const EMPTY_RESPONSE: WorkspaceDiffListResponse = {
  items: [],
  page: 0,
  size: 50,
  totalElements: 0,
  totalPages: 0,
}

function isAbortError(error: unknown): boolean {
  return error instanceof DOMException && error.name === 'AbortError'
    || error instanceof Error && error.name === 'AbortError'
}

/** 提供文件级/单文件 diff，并取消和隔离过期响应。 */
export function useWorkspaceDiff(
  workspaceId: string,
  scopeDir: Ref<WorkspaceSyncScope>,
  from: Ref<WorkspaceVersionRef>,
  to: Ref<WorkspaceVersionRef>,
) {
  const response = ref<WorkspaceDiffListResponse>({ ...EMPTY_RESPONSE })
  const selectedPath = ref<string | null>(null)
  const selectedFile = ref<WorkspaceDiffContentResponse | null>(null)
  const isLoading = ref(false)
  const isFileLoading = ref(false)
  const errorMessage = ref('')
  const fileErrorMessage = ref('')
  const page = ref(0)
  const pageSize = ref(50)
  let listController: AbortController | null = null
  let fileController: AbortController | null = null
  let listSequence = 0
  let fileSequence = 0

  async function load(nextPage = page.value) {
    listController?.abort()
    const controller = new AbortController()
    listController = controller
    const sequence = ++listSequence
    isLoading.value = true
    errorMessage.value = ''
    selectedPath.value = null
    selectedFile.value = null
    const query: WorkspaceDiffQuery = {
      scopeDir: scopeDir.value,
      from: from.value,
      to: to.value,
      page: nextPage,
      size: pageSize.value,
      signal: controller.signal,
    }
    try {
      const next = await getWorkspaceDiffRequest(workspaceId, query)
      if (sequence !== listSequence || controller.signal.aborted) return
      response.value = next
      page.value = next.page
      pageSize.value = next.size
    } catch (error) {
      if (controller.signal.aborted || isAbortError(error) || sequence !== listSequence) return
      errorMessage.value = error instanceof Error ? error.message : translate('ws.diffLoadFailed')
    } finally {
      if (sequence === listSequence) isLoading.value = false
    }
  }

  async function selectFile(path: string) {
    fileController?.abort()
    const controller = new AbortController()
    fileController = controller
    const sequence = ++fileSequence
    selectedPath.value = path
    selectedFile.value = null
    isFileLoading.value = true
    fileErrorMessage.value = ''
    try {
      const next = await getWorkspaceDiffFileRequest(workspaceId, {
        scopeDir: scopeDir.value,
        from: from.value,
        to: to.value,
        path,
        signal: controller.signal,
      })
      if (sequence !== fileSequence || controller.signal.aborted) return
      selectedFile.value = next
    } catch (error) {
      if (controller.signal.aborted || isAbortError(error) || sequence !== fileSequence) return
      fileErrorMessage.value = error instanceof Error ? error.message : translate('ws.fileDiffLoadFailed')
    } finally {
      if (sequence === fileSequence) isFileLoading.value = false
    }
  }

  watch([scopeDir, from, to], () => { void load(0) }, { immediate: true })
  onBeforeUnmount(() => {
    listController?.abort()
    fileController?.abort()
  })

  return {
    response,
    selectedPath,
    selectedFile,
    isLoading,
    isFileLoading,
    errorMessage,
    fileErrorMessage,
    page,
    pageSize,
    load,
    selectFile,
  }
}

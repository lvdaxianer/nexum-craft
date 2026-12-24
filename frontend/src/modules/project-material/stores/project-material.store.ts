import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiError } from '@/api'
import {
  createProjectMaterialRequest, deprecateProjectMaterialRequest, getProjectMaterialRequest,
  listProjectMaterialsRequest, restoreProjectMaterialRequest, updateProjectMaterialRequest,
  uploadProjectMaterialRequest,
  type MaterialPage, type ProjectMaterial, type ProjectMaterialInput, type ProjectMaterialSummary,
} from '../api'
import type { MaterialKindFilter } from '../utils/material-kind'

function summaryPatch(material: ProjectMaterialSummary | ProjectMaterial) {
  return {
    id: material.id, projectId: material.projectId, title: material.title,
    originalFilename: material.originalFilename ?? null, contentType: material.contentType ?? null,
    fileSize: material.fileSize ?? null, downloadable: material.downloadable,
    groupName: material.groupName, tags: [...material.tags], status: material.status,
    aiSearchable: material.aiSearchable, currentVersion: material.currentVersion,
    version: material.version, updatedAt: material.updatedAt,
  }
}

function sameSummary(a: ProjectMaterialSummary, b: ProjectMaterialSummary): boolean {
  return a.id === b.id && a.title === b.title && a.groupName === b.groupName
    && a.originalFilename === b.originalFilename && a.contentType === b.contentType
    && a.fileSize === b.fileSize && a.downloadable === b.downloadable && a.status === b.status
    && a.aiSearchable === b.aiSearchable && a.currentVersion === b.currentVersion
    && a.version === b.version && a.updatedAt === b.updatedAt
    && a.tags.length === b.tags.length && a.tags.every((tag, index) => tag === b.tags[index])
}

export const useProjectMaterialStore = defineStore('project-material', () => {
  const projectId = ref('')
  const items = ref<ProjectMaterialSummary[]>([])
  const selected = ref<ProjectMaterial | null>(null)
  const page = ref(1)
  const pageSize = ref(20)
  const total = ref(0)
  const totalPages = ref(0)
  const keyword = ref('')
  const includeDeprecated = ref(false)
  const kind = ref<MaterialKindFilter>('all')
  const groupName = ref('')
  const loading = ref(false)
  const loadingDetail = ref(false)
  const saving = ref(false)
  const uploading = ref(false)
  const lifecyclePendingId = ref<string | null>(null)
  const error = ref('')
  const errorCode = ref('')
  const permissionDenied = ref(false)
  const detailError = ref('')
  const saveError = ref('')
  const lifecycleError = ref('')
  const requestRevision = ref(0)
  const openRevision = ref(0)
  const details = ref<Record<string, ProjectMaterial>>({})
  const detailInFlight = new Map<string, Promise<ProjectMaterial | null>>()
  let uploadInFlight: Promise<ProjectMaterial> | null = null
  const hasMore = computed(() => page.value < totalPages.value)

  function reset(id: string) {
    requestRevision.value += 1
    openRevision.value += 1
    details.value = {}
    detailInFlight.clear()
    uploadInFlight = null
    projectId.value = id
    items.value = []
    selected.value = null
    page.value = 1
    pageSize.value = 20
    total.value = 0
    totalPages.value = 0
    keyword.value = ''
    includeDeprecated.value = false
    kind.value = 'all'
    groupName.value = ''
    loading.value = false
    loadingDetail.value = false
    saving.value = false
    uploading.value = false
    lifecyclePendingId.value = null
    error.value = ''
    errorCode.value = ''
    permissionDenied.value = false
    detailError.value = ''
    saveError.value = ''
    lifecycleError.value = ''
  }

  function applyPage(result: MaterialPage) {
    const previousById = new Map(items.value.map((item) => [item.id, item]))
    const merged = result.items.map((next) => {
      const prev = previousById.get(next.id)
      if (!prev) return next
      return sameSummary(prev, next) ? prev : Object.assign({}, prev, summaryPatch(next))
    })
    const sameStructure = merged.length === items.value.length && merged.every((item, index) => item.id === items.value[index].id)
    if (sameStructure) {
      merged.forEach((item, index) => {
        if (item !== items.value[index]) items.value[index] = item
      })
    } else {
      items.value = merged
    }
    page.value = result.page
    pageSize.value = result.pageSize
    total.value = result.total
    totalPages.value = result.totalPages
  }

  function mergeIntoCurrentList(material: ProjectMaterialSummary | ProjectMaterial) {
    const index = items.value.findIndex((item) => item.id === material.id)
    if (index >= 0) Object.assign(items.value[index], summaryPatch(material))
  }

  async function load(options: { page?: number; keyword?: string; includeDeprecated?: boolean; kind?: MaterialKindFilter; groupName?: string } = {}) {
    const revision = ++requestRevision.value
    loading.value = true
    error.value = ''
    errorCode.value = ''
    permissionDenied.value = false
    if (options.keyword !== undefined) keyword.value = options.keyword
    if (options.includeDeprecated !== undefined) includeDeprecated.value = options.includeDeprecated
    if (options.kind !== undefined) kind.value = options.kind
    if (options.groupName !== undefined) groupName.value = options.groupName
    const nextPage = options.page ?? 1
    try {
      const result = await listProjectMaterialsRequest(projectId.value, {
        keyword: keyword.value.trim() || undefined,
        includeDeprecated: includeDeprecated.value,
        groupName: groupName.value.trim() || undefined,
        kind: kind.value === 'all' ? undefined : kind.value,
        page: nextPage,
        pageSize: pageSize.value,
      })
      if (revision !== requestRevision.value) return false
      applyPage(result)
      return true
    } catch (requestError) {
      if (revision === requestRevision.value) {
        error.value = requestError instanceof Error ? requestError.message : '资料加载失败'
        errorCode.value = requestError instanceof ApiError ? requestError.code : ''
        permissionDenied.value = requestError instanceof ApiError && requestError.status === 403
      }
      return false
    } finally {
      if (revision === requestRevision.value) loading.value = false
    }
  }

  function open(materialId: string): Promise<ProjectMaterial | null> {
    const pending = detailInFlight.get(materialId)
    if (pending) return pending
    const revision = ++openRevision.value
    loadingDetail.value = true
    detailError.value = ''
    const request = (async () => {
      try {
        const result = await getProjectMaterialRequest(projectId.value, materialId)
        details.value[materialId] = result
        mergeIntoCurrentList(result)
        if (revision === openRevision.value) selected.value = result
        return result
      } catch (requestError) {
        if (revision === openRevision.value) detailError.value = requestError instanceof Error ? requestError.message : '资料读取失败'
        return null
      } finally {
        detailInFlight.delete(materialId)
        loadingDetail.value = detailInFlight.size > 0
      }
    })()
    detailInFlight.set(materialId, request)
    return request
  }

  async function create(input: ProjectMaterialInput) {
    if (saving.value) throw new Error('资料正在保存中')
    saving.value = true
    saveError.value = ''
    try {
      const material = await createProjectMaterialRequest(projectId.value, input)
      details.value[material.id] = material
      selected.value = material
      await load({ page: 1 })
      return material
    } catch (requestError) {
      saveError.value = requestError instanceof ApiError && requestError.code === 'PROJECT_MATERIAL_TITLE_CONFLICT'
        ? '同一分组中已有同名资料，请修改标题。'
        : requestError instanceof Error ? requestError.message : '保存失败'
      throw requestError
    } finally {
      saving.value = false
    }
  }

  async function save(materialId: string, input: ProjectMaterialInput & { version: number }) {
    const saved = await updateProjectMaterialRequest(projectId.value, materialId, input)
    details.value[materialId] = saved
    if (selected.value?.id === materialId) selected.value = saved
    mergeIntoCurrentList(saved)
    saveError.value = ''
    return saved
  }

  function upload(file: File, groupNameValue?: string, tags?: string[]): Promise<ProjectMaterial> {
    if (uploadInFlight) return uploadInFlight
    uploadInFlight = (async () => {
      uploading.value = true
      try {
        const material = await uploadProjectMaterialRequest(projectId.value, file, groupNameValue, tags)
        selected.value = material
        await load({ page: 1 })
        return material
      } finally {
        uploading.value = false
        uploadInFlight = null
      }
    })()
    return uploadInFlight
  }

  async function changeLifecycle(materialId: string, version: number, action: 'deprecate' | 'restore') {
    if (lifecyclePendingId.value) throw new Error('状态变更正在进行中')
    lifecyclePendingId.value = materialId
    lifecycleError.value = ''
    try {
      const updated = action === 'deprecate'
        ? await deprecateProjectMaterialRequest(projectId.value, materialId, version)
        : await restoreProjectMaterialRequest(projectId.value, materialId, version)
      details.value[materialId] = updated
      if (selected.value?.id === materialId) selected.value = updated
      mergeIntoCurrentList(updated)
      if (action === 'deprecate' && !includeDeprecated.value) await load({ page: page.value })
      return updated
    } catch (requestError) {
      lifecycleError.value = requestError instanceof Error ? requestError.message : '状态更新失败'
      throw requestError
    } finally {
      lifecyclePendingId.value = null
    }
  }

  function deprecate(materialId: string, version: number) {
    return changeLifecycle(materialId, version, 'deprecate')
  }

  function restore(materialId: string, version: number) {
    return changeLifecycle(materialId, version, 'restore')
  }

  return {
    error, errorCode, hasMore, includeDeprecated, items, keyword, kind, groupName, load, loading,
    loadingDetail, open, page, pageSize, permissionDenied, projectId, reset, save, saveError,
    saving, selected, detailError, total, totalPages, create, deprecate, restore, upload,
    uploading, lifecyclePendingId, lifecycleError, details,
  }
})

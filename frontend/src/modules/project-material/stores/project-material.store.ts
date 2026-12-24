import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiError } from '@/api'
import { createProjectMaterialRequest, deprecateProjectMaterialRequest, getProjectMaterialRequest, listProjectMaterialsRequest, restoreProjectMaterialRequest, updateProjectMaterialRequest, uploadProjectMaterialRequest, type MaterialPage, type ProjectMaterial, type ProjectMaterialInput, type ProjectMaterialSummary } from '../api'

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
  const loading = ref(false)
  const saving = ref(false)
  const error = ref('')
  const saveError = ref('')
  const requestRevision = ref(0)
  const hasMore = computed(() => page.value < totalPages.value)

  function reset(id: string) {
    projectId.value = id
    items.value = []
    selected.value = null
    page.value = 1
    total.value = 0
    totalPages.value = 0
    keyword.value = ''
    includeDeprecated.value = false
    error.value = ''
    saveError.value = ''
  }

  function applyPage(result: MaterialPage) {
    items.value = result.items
    page.value = result.page
    pageSize.value = result.pageSize
    total.value = result.total
    totalPages.value = result.totalPages
  }

  async function load(options: { page?: number; keyword?: string; includeDeprecated?: boolean } = {}) {
    const revision = ++requestRevision.value
    loading.value = true
    error.value = ''
    if (options.keyword !== undefined) keyword.value = options.keyword
    if (options.includeDeprecated !== undefined) includeDeprecated.value = options.includeDeprecated
    const nextPage = options.page ?? 1
    try {
      const result = await listProjectMaterialsRequest(projectId.value, {
        keyword: keyword.value,
        includeDeprecated: includeDeprecated.value,
        page: nextPage,
        pageSize: pageSize.value,
      })
      if (revision !== requestRevision.value) return false
      applyPage(result)
      return true
    } catch (requestError) {
      if (revision === requestRevision.value) error.value = requestError instanceof Error ? requestError.message : '资料加载失败'
      return false
    } finally {
      if (revision === requestRevision.value) loading.value = false
    }
  }

  async function open(materialId: string) {
    selected.value = await getProjectMaterialRequest(projectId.value, materialId)
    saveError.value = ''
    return selected.value
  }

  async function create(input: ProjectMaterialInput) {
    saving.value = true
    saveError.value = ''
    try {
      const material = await createProjectMaterialRequest(projectId.value, input)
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
    saving.value = true
    saveError.value = ''
    try {
      const material = await updateProjectMaterialRequest(projectId.value, materialId, input)
      selected.value = material
      await load({ page: page.value })
      return material
    } catch (requestError) {
      saveError.value = requestError instanceof ApiError && requestError.code === 'PROJECT_MATERIAL_VERSION_CONFLICT'
        ? '资料已被其他人修改，请重新打开后再保存。'
        : requestError instanceof Error ? requestError.message : '保存失败'
      throw requestError
    } finally {
      saving.value = false
    }
  }

  async function upload(file: File, groupName?: string, tags?: string[]) {
    saving.value = true
    saveError.value = ''
    try {
      const material = await uploadProjectMaterialRequest(projectId.value, file, groupName, tags)
      selected.value = material
      await load({ page: 1 })
      return material
    } finally {
      saving.value = false
    }
  }

  async function deprecate(material: ProjectMaterialSummary) {
    saving.value = true
    saveError.value = ''
    try {
      await deprecateProjectMaterialRequest(projectId.value, material.id, material.version)
      await load({ page: page.value })
    } catch (requestError) {
      saveError.value = requestError instanceof Error ? requestError.message : '状态更新失败'
      throw requestError
    } finally {
      saving.value = false
    }
  }

  async function restore(material: ProjectMaterialSummary) {
    saving.value = true
    saveError.value = ''
    try {
      await restoreProjectMaterialRequest(projectId.value, material.id, material.version)
      await load({ page: page.value })
    } catch (requestError) {
      saveError.value = requestError instanceof Error ? requestError.message : '状态更新失败'
      throw requestError
    } finally {
      saving.value = false
    }
  }

  return { error, hasMore, includeDeprecated, items, keyword, load, loading, open, page, pageSize, projectId, reset, save, saveError, saving, selected, total, totalPages, create, deprecate, restore, upload }
})

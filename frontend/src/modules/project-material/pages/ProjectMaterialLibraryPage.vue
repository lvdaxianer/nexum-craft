<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import {
  ElAlert, ElButton, ElCheckbox, ElDrawer, ElDropdown, ElDropdownItem, ElDropdownMenu,
  ElEmpty, ElForm, ElFormItem, ElInput, ElNotification, ElOption, ElPagination,
  ElRadioButton, ElRadioGroup, ElSelect, ElTable, ElTableColumn, ElTag, ElUpload,
  type UploadFile,
} from 'element-plus'
import { Lock, MoreFilled, Plus, RefreshRight, Search, Upload, UploadFilled } from '@element-plus/icons-vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useI18n } from '@/i18n'
import { downloadProjectMaterialRequest, saveBlobAsFile } from '../api'
import type { ProjectMaterialSummary } from '../api'
import { formatFileSize, getMaterialKind, isTextEditableMaterial, materialBadgeText, type MaterialKindFilter } from '../utils/material-kind'
import { useProjectMaterialStore } from '../stores/project-material.store'
import { useMaterialDrawerState } from '../composables/use-material-drawer'
import MaterialDetailDrawer from '../components/MaterialDetailDrawer.vue'

const MAX_UPLOAD_BYTES = 10_000_000
const route = useRoute()
const { t, locale } = useI18n()
const store = useProjectMaterialStore()
const { items, loading, error, permissionDenied, page, pageSize, total, totalPages } = storeToRefs(store)
const { detailDrawerOpen, detailDrawerMaterialId, detailDrawerView, justUploadedId } = useMaterialDrawerState()

const projectId = computed(() => String(route.params.id))
const detailDrawerRef = ref<InstanceType<typeof MaterialDetailDrawer>>()
const selectedKind = ref<MaterialKindFilter>('all')
const keywordInput = ref('')
const groupInput = ref('')
let searchTimer: number | undefined

const kindTabs = computed(() => [
  { value: 'all' as const, label: t('mat.tabAll') },
  { value: 'markdown' as const, label: t('mat.tabMarkdown') },
  { value: 'pdf' as const, label: t('mat.tabPdf') },
  { value: 'word' as const, label: t('mat.tabWord') },
  { value: 'excel' as const, label: t('mat.tabExcel') },
  { value: 'image' as const, label: t('mat.tabImage') },
])
const groupOptions = computed(() => {
  const groups = new Set<string>()
  if (groupInput.value.trim()) groups.add(groupInput.value.trim())
  items.value.forEach((item) => { if (item.groupName) groups.add(item.groupName) })
  return [...groups].sort()
})
const hasActiveFilters = computed(() => Boolean(keywordInput.value.trim() || groupInput.value.trim() || selectedKind.value !== 'all' || store.includeDeprecated))
const downloadingIds = ref<string[]>([])

function isEditableRow(row: ProjectMaterialSummary): boolean { return isTextEditableMaterial(row) }
function kindClass(row: ProjectMaterialSummary): string { return `badge--${getMaterialKind(row)}` }

function formatTime(iso: string): string {
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return iso
  return new Intl.DateTimeFormat(locale.value === 'zh' ? 'zh-CN' : 'en-US', { month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false }).format(date)
}

async function loadMaterials(nextPage = page.value, options: { keyword?: string; groupName?: string; kind?: MaterialKindFilter; includeDeprecated?: boolean } = {}) {
  await store.load({ page: nextPage, ...options })
}

function onKindChange(value: string | number | boolean | undefined) {
  const next = (typeof value === 'string' ? value : 'all') as MaterialKindFilter
  selectedKind.value = next
  void loadMaterials(1, { kind: next })
}

function onGroupChange(value: string) {
  groupInput.value = value || ''
  void loadMaterials(1, { groupName: groupInput.value })
}

function onDeprecatedChange(value: string | number | boolean) {
  void loadMaterials(1, { includeDeprecated: Boolean(value) })
}

function onPageChange(nextPage: number) { void loadMaterials(nextPage) }
function onPageSizeChange(nextSize: number) { store.pageSize = nextSize; void loadMaterials(1) }

function clearFilters() {
  clearTimeout(searchTimer)
  keywordInput.value = ''
  groupInput.value = ''
  selectedKind.value = 'all'
  store.includeDeprecated = false
  void loadMaterials(1, { keyword: '', groupName: '', kind: 'all', includeDeprecated: false })
}

watch(keywordInput, (value) => {
  clearTimeout(searchTimer)
  searchTimer = window.setTimeout(() => { void loadMaterials(1, { keyword: value }) }, 250)
})

function openContentDrawer(materialId: string, view: 'content' | 'info' = 'content') {
  justUploadedId.value = null
  detailDrawerView.value = view
  detailDrawerMaterialId.value = materialId
  detailDrawerOpen.value = true
}

function openRowPrimary(row: ProjectMaterialSummary) {
  openContentDrawer(row.id, 'content')
}

function handleRowClick(row: ProjectMaterialSummary) { openRowPrimary(row) }

function handleRowCommand(command: string | number | object, id: string) {
  const action = String(command)
  if (action === 'preview') { const row = items.value.find((item) => item.id === id); if (row) openRowPrimary(row) }
  else if (action === 'info') openContentDrawer(id, 'info')
  else if (action === 'download') void downloadRowById(id)
  else if (action === 'deprecate' || action === 'restore') openLifecycleConfirm(id, action)
}

async function downloadRowById(id: string) {
  if (downloadingIds.value.includes(id)) return
  downloadingIds.value = [...downloadingIds.value, id]
  try {
    const result = await downloadProjectMaterialRequest(projectId.value, id)
    saveBlobAsFile(result.blob, result.filename)
  } catch (requestError) {
    notify('error', requestError instanceof Error ? requestError.message : t('mat.previewFailed'))
  } finally {
    downloadingIds.value = downloadingIds.value.filter((item) => item !== id)
  }
}

function notify(type: 'success' | 'error', message: string) {
  ElNotification({
    type,
    title: type === 'success' ? t('mat.notifySuccess') : t('mat.notifyError'),
    message,
    duration: type === 'success' ? 3000 : 5000,
    position: 'top-right',
    showClose: true,
    customClass: detailDrawerOpen.value
      ? 'materials-toast materials-toast--detail-offset'
      : 'materials-toast',
  })
}

async function performDetailClose(close: () => void) {
  if (closingDetailBusy.value) return
  closingDetailBusy.value = true
  try {
    const ok = detailDrawerRef.value ? await detailDrawerRef.value.beforeClose() : true
    if (ok) close()
  } finally {
    closingDetailBusy.value = false
  }
}
const closingDetailBusy = ref(false)

function handleDetailBeforeClose(done: () => void) { void performDetailClose(done) }
function requestCloseDetail() { void performDetailClose(() => { detailDrawerOpen.value = false }) }
function handleDetailModelUpdate(open: boolean) {
  if (!open) { detailDrawerOpen.value = false; justUploadedId.value = null }
}
function discardAndCloseDetail() {
  detailDrawerOpen.value = false
  justUploadedId.value = null
}

const uploadOpen = ref(false)
const uploadFileList = ref<UploadFile[]>([])
const selectedUploadFile = ref<File | null>(null)
const uploadGroup = ref('')
const uploadTags = ref('')
const uploadAutoPreview = ref(true)
const submittingUpload = ref(false)
const uploadError = ref('')

function openUploadDrawer() {
  resetUploadForm()
  uploadOpen.value = true
}

function resetUploadForm() {
  uploadFileList.value = []
  selectedUploadFile.value = null
  uploadGroup.value = ''
  uploadTags.value = ''
  uploadAutoPreview.value = true
  uploadError.value = ''
}

function applySelectedFile(raw: File) {
  if (raw.size > MAX_UPLOAD_BYTES) {
    uploadError.value = t('mat.fileTooLarge')
    selectedUploadFile.value = null
    uploadFileList.value = []
    return
  }
  selectedUploadFile.value = raw
  uploadError.value = ''
}

function onNativeFileChange(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input?.files?.[0]
  if (file) applySelectedFile(file)
}

function onUploadFileChange(uploadFile: UploadFile) {
  const raw = uploadFile.raw
  if (!raw) return
  applySelectedFile(raw)
  if (!uploadError.value && uploadFileList.value.length !== 1) uploadFileList.value = [uploadFile]
}

function onUploadFileRemove() {
  selectedUploadFile.value = null
}

function beforeUploadClose(done: () => void) {
  if (!submittingUpload.value) done()
}

function closeUploadDrawer() {
  if (!submittingUpload.value) uploadOpen.value = false
}

async function submitUploadForm() {
  const file = selectedUploadFile.value
  if (!file || submittingUpload.value) return
  submittingUpload.value = true
  uploadError.value = ''
  const autoPreview = uploadAutoPreview.value
  try {
    const material = await store.upload(file, uploadGroup.value, uploadTags.value.split(/[,，]/).map((tag) => tag.trim()).filter(Boolean))
    uploadOpen.value = false
    resetUploadForm()
    if (autoPreview) {
      justUploadedId.value = material.id
      detailDrawerView.value = 'content'
      detailDrawerMaterialId.value = material.id
      detailDrawerOpen.value = true
    } else {
      notify('success', t('mat.uploadToastSuccess', { name: material.title }))
    }
  } catch (requestError) {
    uploadError.value = `${t('mat.uploadFailed')} ${requestError instanceof Error && requestError.message ? `（${requestError.message}）` : ''}`
  } finally {
    submittingUpload.value = false
  }
}

const createOpen = ref(false)
const creating = ref(false)
const createTitle = ref('')
const createGroup = ref('')
const createTags = ref('')
const createContent = ref('')
const createOpenAfter = ref(true)
const createError = ref('')

function openCreateDrawer() {
  createTitle.value = ''
  createGroup.value = ''
  createTags.value = ''
  createContent.value = ''
  createOpenAfter.value = true
  createError.value = ''
  createOpen.value = true
}

function beforeCreateClose(done: () => void) {
  if (!creating.value) done()
}

function closeCreateDrawer() {
  if (!creating.value) createOpen.value = false
}

async function submitCreateForm() {
  if (creating.value) return
  createError.value = ''
  if (!createTitle.value.trim()) { createError.value = t('mat.titleRequired'); return }
  creating.value = true
  const openAfter = createOpenAfter.value
  try {
    const material = await store.create({
      title: createTitle.value.trim(), content: createContent.value,
      groupName: createGroup.value.trim() || null,
      tags: createTags.value.split(/[,，]/).map((tag) => tag.trim()).filter(Boolean).slice(0, 16),
      aiSearchable: true,
    })
    createOpen.value = false
    if (openAfter) openContentDrawer(material.id, 'content')
    else notify('success', t('mat.createSuccess', { name: material.title }))
  } catch (requestError) {
    createError.value = store.saveError || (requestError instanceof Error ? requestError.message : t('mat.saveFailed'))
  } finally {
    creating.value = false
  }
}

const confirmAction = ref<'deprecate' | 'restore' | null>(null)
const confirmTargetId = ref<string | null>(null)
const confirmTargetName = ref('')
const confirmOpen = computed(() => Boolean(confirmAction.value && confirmTargetId.value))
const confirmPending = computed(() => Boolean(store.lifecyclePendingId))

function openLifecycleConfirm(id: string, action: 'deprecate' | 'restore') {
  const row = store.items.find((item) => item.id === id)
  confirmTargetId.value = id
  confirmTargetName.value = row?.title || id
  confirmAction.value = action
  store.lifecycleError = ''
}

function closeLifecycleConfirm() {
  if (store.lifecyclePendingId) return
  confirmAction.value = null
  confirmTargetId.value = null
  store.lifecycleError = ''
}

function beforeLifecycleClose(done: () => void) {
  if (!store.lifecyclePendingId) done()
}

async function executeLifecycle() {
  const id = confirmTargetId.value
  const action = confirmAction.value
  if (!id || !action || store.lifecyclePendingId) return
  const row = store.items.find((item) => item.id === id)
  const version = row?.version ?? (store.selected?.id === id ? store.selected?.version : undefined)
  if (version === undefined) return
  try {
    if (action === 'deprecate') await store.deprecate(id, version)
    else await store.restore(id, version)
    notify('success', t(action === 'deprecate' ? 'mat.depSuccess' : 'mat.restoreSuccess', { name: confirmTargetName.value }))
    closeLifecycleConfirm()
  } catch {
    // Persistent error stays inside the open confirmation drawer via store.lifecycleError.
  }
}

onMounted(() => {
  store.reset(projectId.value)
  selectedKind.value = 'all'
  void loadMaterials(1)
})

watch(projectId, (id) => {
  store.reset(id)
  selectedKind.value = 'all'
  keywordInput.value = ''
  groupInput.value = ''
  void loadMaterials(1)
})

onBeforeUnmount(() => {
  clearTimeout(searchTimer)
  detailDrawerOpen.value = false
})
</script>

<template>
  <div class="materials-page">
    <header class="materials-header">
      <div class="materials-heading">
        <p class="eyebrow">{{ t('mat.eyebrow') }}</p>
        <h1>{{ t('mat.title') }}</h1>
        <p class="page-desc">{{ t('mat.desc') }}</p>
      </div>
      <div class="header-actions">
        <div class="header-buttons">
          <ElButton class="upload-button" :icon="Upload" data-testid="open-upload-drawer" @click="openUploadDrawer">{{ t('mat.uploadBtn') }}</ElButton>
          <ElButton type="primary" :icon="Plus" data-testid="open-create-drawer" @click="openCreateDrawer">{{ t('mat.createBtn') }}</ElButton>
        </div>
        <small>{{ t('mat.uploadHint') }}</small>
      </div>
    </header>

    <section class="materials-card" :aria-label="t('mat.title')">
      <div class="materials-toolbar">
        <ElRadioGroup :model-value="selectedKind" class="kind-tabs" size="small" role="tablist" @change="onKindChange">
          <ElRadioButton v-for="tab in kindTabs" :key="tab.value" :value="tab.value" :data-type-tab="tab.value" role="tab" :aria-selected="selectedKind === tab.value">{{ tab.label }}</ElRadioButton>
        </ElRadioGroup>

        <div class="toolbar-filters">
          <ElInput v-model="keywordInput" class="keyword-input" clearable :prefix-icon="Search" :placeholder="t('mat.searchPh')" :aria-label="t('mat.searchPh')" />
          <ElSelect :model-value="groupInput" class="group-select" clearable filterable allow-create default-first-option :placeholder="t('mat.groupFilterPh')" :aria-label="t('mat.groupFilterPh')" @change="onGroupChange">
            <ElOption v-for="group in groupOptions" :key="group" :label="group" :value="group" />
          </ElSelect>
          <ElCheckbox :model-value="store.includeDeprecated" @change="onDeprecatedChange">{{ t('mat.showDeprecated') }}</ElCheckbox>
          <ElButton :icon="RefreshRight" data-testid="refresh-materials-button" :loading="loading && items.length > 0" @click="loadMaterials(page)">{{ t('mat.refresh') }}</ElButton>
          <span class="total-text">{{ t('mat.total', { count: total }) }}</span>
        </div>
      </div>

      <div v-if="!items.length" class="list-empty-region">
        <ListSkeleton v-if="loading" variant="row" :count="6" />
        <div v-else-if="permissionDenied" class="state-panel" data-testid="permission-denied-state">
          <Lock class="state-icon" aria-hidden="true" />
          <strong>{{ t('mat.permissionTitle') }}</strong>
          <p>{{ t('mat.permissionDesc') }}</p>
          <RouterLink class="back-project-link" :to="`/projects/${projectId}`">← {{ t('common.backHome') }}</RouterLink>
        </div>
        <div v-else-if="error" class="state-panel" role="alert">
          <strong>{{ t('mat.loadFailed') }}</strong>
          <p>{{ error }}</p>
          <ElButton type="primary" plain data-testid="retry-list-button" @click="loadMaterials(page)">{{ t('mat.retry') }}</ElButton>
        </div>
        <ElEmpty v-else :description="hasActiveFilters ? t('mat.emptyFiltered') : t('mat.emptyTitle')" :image-size="72">
          <p class="empty-desc">{{ t('mat.emptyDesc') }}</p>
          <ElButton v-if="hasActiveFilters" data-testid="clear-material-filters" @click="clearFilters">{{ t('mat.clearFilters') }}</ElButton>
          <ElButton v-else type="primary" data-testid="empty-upload-button" @click="openUploadDrawer">{{ t('mat.uploadBtn') }}</ElButton>
        </ElEmpty>
      </div>

      <div v-else class="materials-table" data-testid="materials-table" :class="{ 'is-refreshing': loading && items.length > 0 }">
        <ElAlert v-if="error" class="refresh-error-alert" type="error" :title="error" :closable="false" show-icon role="alert">
          <template #default><ElButton link type="primary" @click="loadMaterials(page)">{{ t('mat.retry') }}</ElButton></template>
        </ElAlert>

        <ElTable
          :data="items"
          row-key="id"
          class="materials-el-table"
          :aria-label="t('mat.title')"
          :aria-busy="loading"
          @row-click="handleRowClick"
        >
          <ElTableColumn :label="t('mat.colName')" min-width="236">
            <template #default="{ row }">
              <div class="name-cell">
                <span class="file-badge" :class="kindClass(row as ProjectMaterialSummary)">{{ materialBadgeText(row as ProjectMaterialSummary) }}</span>
                <span class="name-text">
                  <strong :title="row.title">{{ row.title }}</strong>
                  <small :title="row.originalFilename || row.title">{{ row.originalFilename || t('mat.formatMarkdown') }}</small>
                </span>
              </div>
            </template>
          </ElTableColumn>
          <ElTableColumn :label="t('mat.colGroup')" min-width="96" show-overflow-tooltip>
            <template #default="{ row }"><span class="secondary-text">{{ row.groupName || t('mat.ungrouped') }}</span></template>
          </ElTableColumn>
          <ElTableColumn :label="t('mat.colTags')" min-width="124">
            <template #default="{ row }">
              <div class="tags-cell">
                <ElTag v-for="tag in (row.tags as string[]).slice(0, 2)" :key="tag" size="small" effect="plain">{{ tag }}</ElTag>
                <span v-if="(row.tags as string[]).length > 2" class="tag-more">+{{ (row.tags as string[]).length - 2 }}</span>
              </div>
            </template>
          </ElTableColumn>
          <ElTableColumn :label="t('mat.colSize')" min-width="84" align="right">
            <template #default="{ row }"><span class="num-text">{{ formatFileSize(row.fileSize) }}</span></template>
          </ElTableColumn>
          <ElTableColumn :label="t('mat.colVersion')" width="64" align="center">
            <template #default="{ row }"><span class="num-text">v{{ row.currentVersion }}</span></template>
          </ElTableColumn>
          <ElTableColumn :label="t('mat.colUpdated')" min-width="126">
            <template #default="{ row }"><span class="time-text">{{ formatTime(row.updatedAt) }}</span></template>
          </ElTableColumn>
          <ElTableColumn :label="t('mat.colStatus')" width="88" align="center">
            <template #default="{ row }">
              <span class="status-cell" :class="{ deprecated: row.status === 'DEPRECATED' }"><i aria-hidden="true"></i>{{ row.status === 'ACTIVE' ? t('mat.statusActive') : t('mat.statusDeprecated') }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn :label="t('mat.colActions')" width="196" align="right">
            <template #default="{ row }">
              <div class="row-actions" @click.stop>
                <ElButton link type="primary" :data-testid="`preview-${row.id}`" @click="openContentDrawer(row.id, 'content')">{{ t('mat.preview') }}</ElButton>
                <ElButton v-if="isEditableRow(row as ProjectMaterialSummary)" link type="primary" :data-testid="`edit-${row.id}`" @click="openContentDrawer(row.id, 'content')">{{ t('mat.edit') }}</ElButton>
                <ElButton v-else link :loading="downloadingIds.includes(row.id)" :disabled="downloadingIds.includes(row.id)" :data-testid="`download-${row.id}`" @click="downloadRowById(row.id)">{{ t('mat.download') }}</ElButton>
                <ElDropdown trigger="click" @command="handleRowCommand($event, row.id)">
                  <ElButton link class="more-button" :data-testid="`row-more-${row.id}`" :aria-label="t('mat.moreActions', { name: row.title })"><MoreFilled /></ElButton>
                  <template #dropdown>
                    <ElDropdownMenu class="materials-row-menu">
                      <ElDropdownItem command="info">{{ t('mat.info') }}</ElDropdownItem>
                      <ElDropdownItem v-if="isEditableRow(row as ProjectMaterialSummary)" command="download">{{ t('mat.downloadOriginal') }}</ElDropdownItem>
                      <ElDropdownItem v-if="row.status === 'ACTIVE'" command="deprecate" divided class="is-danger-item" :data-testid="`deprecate-${row.id}`">{{ t('mat.deprecate') }}</ElDropdownItem>
                      <ElDropdownItem v-else command="restore" divided :data-testid="`restore-${row.id}`">{{ t('mat.restore') }}</ElDropdownItem>
                    </ElDropdownMenu>
                  </template>
                </ElDropdown>
              </div>
            </template>
          </ElTableColumn>
        </ElTable>

        <div class="list-footer">
          <span class="footer-hint">{{ t('mat.listHint') }}</span>
          <ElPagination
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            :total-pages="totalPages"
            :current-page="page"
            :page-size="pageSize"
            :page-sizes="[10, 20, 50]"
            :disabled="loading"
            @current-change="onPageChange"
            @size-change="onPageSizeChange"
          />
        </div>
      </div>
    </section>

    <ElDrawer
      :model-value="detailDrawerOpen"
      size="min(1120px, 86vw)"
      direction="rtl"
      :with-header="false"
      destroy-on-close
      class="material-detail-drawer"
      :aria-label="t('mat.preview')"
      :before-close="handleDetailBeforeClose"
      @update:model-value="handleDetailModelUpdate"
      @closed="detailDrawerMaterialId = null"
    >
      <div v-if="detailDrawerMaterialId && detailDrawerOpen" data-testid="material-detail-drawer" class="detail-drawer-mount">
        <MaterialDetailDrawer
          ref="detailDrawerRef"
          :material-id="detailDrawerMaterialId"
          @request-close="requestCloseDetail"
          @discard-close="discardAndCloseDetail"
        />
      </div>
    </ElDrawer>

    <ElDrawer v-model="uploadOpen" :title="t('mat.uploadTitle')" size="min(560px, 90vw)" direction="rtl" destroy-on-close :before-close="beforeUploadClose" class="material-form-drawer">
      <div v-if="uploadOpen" class="form-drawer-body">
        <p class="form-subtitle">{{ t('mat.uploadSub') }}</p>
        <ElForm label-position="top" @submit.prevent>
          <ElFormItem>
            <div class="uploader-host" @change.capture="onNativeFileChange"><ElUpload
              v-model:file-list="uploadFileList"
              drag
              action="#"
              :auto-upload="false"
              :limit="1"
              class="material-uploader"
              :disabled="submittingUpload"
              @change="onUploadFileChange"
              @remove="onUploadFileRemove"
            >
              <UploadFilled class="upload-illustration" aria-hidden="true" />
              <div class="el-upload__text">{{ t('mat.dropText') }}</div>
              <template #tip><div class="upload-tip">{{ t('mat.dropHint') }}</div></template>
            </ElUpload></div>
          </ElFormItem>
          <ElFormItem :label="t('mat.fieldGroup')"><ElInput v-model="uploadGroup" :disabled="submittingUpload" maxlength="128" :placeholder="t('mat.groupPh')" /></ElFormItem>
          <ElFormItem :label="t('mat.fieldTags')"><ElInput v-model="uploadTags" :disabled="submittingUpload" :placeholder="t('mat.fieldTagsPh')" /></ElFormItem>
          <ElFormItem>
            <ElCheckbox v-model="uploadAutoPreview" :disabled="submittingUpload">{{ t('mat.autoPreview') }}</ElCheckbox>
            <p class="field-hint">{{ t('mat.autoPreviewHint') }}</p>
          </ElFormItem>
        </ElForm>
        <ElAlert v-if="uploadError" type="error" :title="uploadError" :closable="false" show-icon data-testid="upload-error" role="alert" />
      </div>
      <template #footer>
        <template v-if="uploadOpen"><ElButton :disabled="submittingUpload" @click="closeUploadDrawer">{{ t('mat.cancel') }}</ElButton><ElButton type="primary" :loading="submittingUpload" :disabled="submittingUpload || !selectedUploadFile" data-testid="submit-upload-button" @click="submitUploadForm">{{ submittingUpload ? t('mat.uploading') : t('mat.submitUpload') }}</ElButton></template>
      </template>
    </ElDrawer>

    <ElDrawer v-model="createOpen" :title="t('mat.createTitle')" size="min(560px, 90vw)" direction="rtl" destroy-on-close :before-close="beforeCreateClose" class="material-form-drawer">
      <div v-if="createOpen" class="form-drawer-body">
        <p class="form-subtitle">{{ t('mat.createSub') }}</p>
        <ElForm label-position="top" @submit.prevent>
          <ElFormItem :label="t('mat.fieldTitle')" required><ElInput v-model="createTitle" :disabled="creating" maxlength="160" /></ElFormItem>
          <div class="form-grid-two">
            <ElFormItem :label="t('mat.fieldGroup')"><ElInput v-model="createGroup" :disabled="creating" maxlength="128" :placeholder="t('mat.groupPh')" /></ElFormItem>
            <ElFormItem :label="t('mat.fieldTags')"><ElInput v-model="createTags" :disabled="creating" :placeholder="t('mat.fieldTagsPh')" /></ElFormItem>
          </div>
          <ElFormItem :label="t('mat.fieldContent')"><ElInput v-model="createContent" type="textarea" :rows="10" :disabled="creating" placeholder="# Markdown" /></ElFormItem>
          <ElFormItem><ElCheckbox v-model="createOpenAfter" :disabled="creating">{{ t('mat.openAfterCreate') }}</ElCheckbox></ElFormItem>
        </ElForm>
        <ElAlert v-if="createError" type="error" :title="createError" :closable="false" show-icon role="alert" />
      </div>
      <template #footer>
        <template v-if="createOpen"><ElButton :disabled="creating" @click="closeCreateDrawer">{{ t('mat.cancel') }}</ElButton><ElButton type="primary" :loading="creating" :disabled="creating" data-testid="submit-create-button" @click="submitCreateForm">{{ creating ? t('mat.saving') : t('mat.save') }}</ElButton></template>
      </template>
    </ElDrawer>

    <ElDrawer :model-value="confirmOpen" size="min(560px, 90vw)" direction="rtl" destroy-on-close :before-close="beforeLifecycleClose" class="material-form-drawer" @update:model-value="(open: boolean) => { if (!open) closeLifecycleConfirm() }">
      <template #header>
        <div class="confirm-header-copy">
          <span class="eyebrow">{{ confirmAction === 'deprecate' ? t('mat.confirmDepEyebrow') : t('mat.confirmRestoreEyebrow') }}</span>
          <strong>{{ confirmAction === 'deprecate' ? t('mat.confirmDepTitle') : t('mat.confirmRestoreTitle') }}</strong>
        </div>
      </template>
      <div v-if="confirmOpen" class="form-drawer-body">
        <div class="confirm-target"><span class="file-badge badge--other">FILE</span><div><strong>{{ confirmTargetName }}</strong><small>{{ t('mat.colVersion') }} · v{{ store.items.find(i => i.id === confirmTargetId)?.version ?? '' }}</small></div></div>
        <p class="confirm-desc">{{ confirmAction === 'deprecate' ? t('mat.confirmDepDesc', { name: confirmTargetName }) : t('mat.confirmRestoreDesc', { name: confirmTargetName }) }}</p>
        <ElAlert v-if="store.lifecycleError" type="error" :title="store.lifecycleError || t('mat.lifecycleFailed')" :closable="false" show-icon data-testid="lifecycle-error" role="alert" />
      </div>
      <template #footer>
        <template v-if="confirmOpen"><ElButton :disabled="confirmPending" @click="closeLifecycleConfirm">{{ t('mat.cancel') }}</ElButton><ElButton :type="confirmAction === 'deprecate' ? 'danger' : 'primary'" :loading="confirmPending" :disabled="confirmPending" data-testid="confirm-lifecycle-button" @click="executeLifecycle">{{ confirmPending ? t('mat.working') : (confirmAction === 'deprecate' ? t('mat.deprecate') : t('mat.restore')) }}</ElButton></template>
      </template>
    </ElDrawer>
  </div>
</template>

<style lang="scss" scoped>
.materials-page { display: flex; flex-direction: column; gap: 0.75rem; min-width: 0; }
.materials-header, .materials-card { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.materials-header { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.85rem 1.25rem; padding: 0.85rem 1.2rem; }
.materials-heading { min-width: 0; }.eyebrow { margin: 0; color: var(--color-accent); font-size: var(--font-size-xs); font-weight: 600; letter-spacing: 0.16em; }
h1 { margin: 0.2rem 0 0.15rem; color: var(--color-text-primary); font-size: var(--font-size-title); line-height: 1.3; font-weight: 700; letter-spacing: -0.01em; }
.page-desc { margin: 0; color: var(--color-text-secondary); font-size: var(--font-size-sm); }
.header-actions { display: grid; justify-items: end; gap: 0.3rem; }.header-actions small { color: var(--color-text-muted); font-size: var(--font-size-xs); }.header-buttons { display: flex; flex-wrap: wrap; gap: 0.5rem; }
.upload-button { border-color: var(--color-accent-line); color: var(--color-accent-strong); }
.materials-card { overflow: hidden; }
.materials-toolbar { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.65rem 1rem; padding: 0.65rem 1rem; border-bottom: 1px solid var(--color-border); }
.kind-tabs { gap: 0.25rem; padding: 0.18rem 0.25rem; border: 1px solid var(--color-border); border-radius: var(--radius-pill); background: var(--color-surface-inset); }
.kind-tabs :deep(.el-radio-button__inner) { height: 1.8rem; padding: 0 0.75rem; border: 0 !important; border-radius: var(--radius-pill); background: transparent; box-shadow: none !important; color: var(--color-text-secondary); font-size: var(--font-size-sm); line-height: 1.8rem; }
.kind-tabs :deep(.el-radio-button.is-active .el-radio-button__inner) { background: var(--color-surface); color: var(--color-accent-strong); font-weight: 600; }
.toolbar-filters { display: flex; flex-wrap: wrap; align-items: center; gap: 0.55rem; }.keyword-input { width: 15.5rem; }.group-select { width: 10.5rem; }.total-text { color: var(--color-text-muted); font-size: var(--font-size-sm); white-space: nowrap; font-variant-numeric: tabular-nums; }
.list-empty-region { padding: 1rem; }.list-empty-region :deep(.el-empty) { padding: 2rem 0; }.empty-desc { margin: 0 0 0.75rem; color: var(--color-text-muted); font-size: var(--font-size-sm); }
.state-panel { min-height: 16rem; display: grid; place-content: center; justify-items: center; gap: 0.55rem; text-align: center; color: var(--color-text-secondary); font-size: var(--font-size-sm); }.state-panel p { margin: 0; max-width: 30rem; }.state-panel strong { color: var(--color-text-primary); font-size: var(--font-size-md); }.state-icon { width: 2.2rem; height: 2.2rem; color: var(--color-accent); }.back-project-link { color: var(--color-accent-strong); text-decoration: none; }
.materials-table { width: 100%; }.materials-table :deep(.el-table) { transition: none; }
.refresh-error-alert { border-radius: 0; }
.materials-el-table { width: 100%; --el-table-border-color: var(--color-border); --el-table-header-bg-color: var(--color-surface-inset); --el-table-row-hover-bg-color: var(--color-accent-soft); --el-table-text-color: var(--color-text-primary); }
.materials-el-table :deep(.el-table__header th) { padding: 0.45rem 0; color: var(--color-text-secondary); font-size: var(--font-size-sm); font-weight: 600; }
.materials-el-table :deep(.el-table__body td.el-table__cell) { padding: 0.2rem 0; font-size: var(--font-size-base); }
.materials-el-table :deep(.el-table__cell .cell) { line-height: 1.25; }
.materials-el-table :deep(.el-table__row) { cursor: pointer; }
.name-cell { display: flex; align-items: center; gap: 0.6rem; min-width: 0; }
.file-badge { width: 1.9rem; height: 1.9rem; flex-shrink: 0; display: grid; place-items: center; border-radius: var(--radius-sm); font-size: var(--font-size-xs); font-weight: 700; }
.badge--pdf { background: var(--color-pdf-soft); color: var(--color-pdf-ink); }.badge--word { background: var(--color-doc-soft); color: var(--color-doc-ink); }.badge--excel { background: var(--color-xls-soft); color: var(--color-xls-ink); }.badge--image { background: var(--color-img-soft); color: var(--color-img-ink); }.badge--markdown { background: var(--color-surface-raised); color: var(--color-text-primary); border: 1px solid var(--color-border); }.badge--other { background: var(--color-surface-raised); color: var(--color-text-secondary); }
.name-text { min-width: 0; display: grid; gap: 0.1rem; line-height: 1.25; }.name-text strong { overflow: hidden; color: var(--color-text-primary); font-size: var(--font-size-base); font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }.name-text small { overflow: hidden; color: var(--color-text-muted); font-size: var(--font-size-xs); text-overflow: ellipsis; white-space: nowrap; }
.secondary-text { color: var(--color-text-secondary); font-size: var(--font-size-sm); }.tags-cell { display: flex; align-items: center; flex-wrap: nowrap; gap: 0.25rem; overflow: hidden; }.tags-cell :deep(.el-tag) { max-width: 5.5rem; font-size: var(--font-size-xs); }.tag-more { color: var(--color-text-muted); font-size: var(--font-size-xs); }
.num-text { color: var(--color-text-secondary); font-size: var(--font-size-sm); font-variant-numeric: tabular-nums; }.time-text { color: var(--color-text-secondary); font-size: var(--font-size-xs); font-variant-numeric: tabular-nums; }
.status-cell { display: inline-flex; align-items: center; gap: 0.35rem; color: var(--color-text-secondary); font-size: var(--font-size-sm); white-space: nowrap; }.status-cell i { width: 0.4rem; height: 0.4rem; border-radius: 50%; background: var(--color-accent); }.status-cell.deprecated i { background: var(--color-border-strong); }
.row-actions { display: flex; align-items: center; justify-content: flex-end; gap: 0.25rem; white-space: nowrap; }.row-actions :deep(.el-button) { margin-left: 0; padding: 0 0.25rem; font-size: var(--font-size-base); }.row-actions .more-button { flex-shrink: 0; }.row-actions :deep(.el-dropdown) { margin-left: 0.1rem; vertical-align: middle; flex-shrink: 0; }.more-button { padding: 0 0.25rem; color: var(--color-text-muted); }.more-button :deep(svg) { width: 0.95rem; height: 0.95rem; }
.list-footer { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem 1rem; padding: 0.55rem 1rem; border-top: 1px solid var(--color-border); }.footer-hint { color: var(--color-text-muted); font-size: var(--font-size-xs); }
.detail-drawer-mount { height: 100%; display: flex; flex-direction: column; overflow: hidden; }
.form-drawer-body { display: grid; gap: 0.85rem; }.form-subtitle { margin: 0; color: var(--color-text-secondary); font-size: var(--font-size-sm); }.field-hint { width: 100%; margin: 0.25rem 0 0; color: var(--color-text-muted); font-size: var(--font-size-xs); line-height: 1.5; }.form-grid-two { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; }.form-grid-two .el-form-item { min-width: 0; }
.material-uploader, .uploader-host { width: 100%; }.material-uploader :deep(.el-upload), .material-uploader :deep(.el-upload-dragger) { width: 100%; }.material-uploader :deep(.el-upload-dragger) { padding: 1.35rem 1rem; }.upload-illustration { width: 1.75rem; height: 1.75rem; margin: 0 auto 0.5rem; color: var(--color-accent); }.upload-tip { color: var(--color-text-muted); font-size: var(--font-size-xs); line-height: 1.5; }
.confirm-header-copy { display: grid; gap: 0.25rem; }.confirm-header-copy strong { color: var(--color-text-primary); font-size: var(--font-size-title); line-height: 1.3; }.confirm-target { display: flex; align-items: center; gap: 0.7rem; padding: 0.7rem 0.85rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }.confirm-target div { display: grid; gap: 0.15rem; }.confirm-target small { color: var(--color-text-muted); font-size: var(--font-size-xs); }.confirm-desc { margin: 0; color: var(--color-text-secondary); font-size: var(--font-size-base); line-height: 1.7; }
@media (max-width: 1280px) { .keyword-input { width: 13.5rem; }.group-select { width: 9.5rem; } }
@media (max-width: 900px) { .header-actions { justify-items: start; }.materials-toolbar { align-items: stretch; flex-direction: column; }.keyword-input, .group-select { flex: 1; min-width: 8rem; width: auto; } }
</style>

<style lang="scss">
.detail-drawer-mount .el-drawer__body, .material-detail-drawer .el-drawer__body { height: 100%; padding: 0; overflow: hidden; }
.material-form-drawer .el-drawer__header { margin-bottom: 0; padding: 1rem 1.25rem; border-bottom: 1px solid var(--color-border); color: var(--color-text-primary); font-size: var(--font-size-title); font-weight: 700; }
.material-form-drawer .el-drawer__footer { border-top: 1px solid var(--color-border); padding: 0.75rem 1.25rem; }
.materials-row-menu .el-dropdown-menu__item.is-danger-item { color: var(--color-danger-ink) !important; }
.materials-row-menu .el-dropdown-menu__item.is-danger-item:hover { background: var(--color-danger-soft); }
.materials-toast.el-notification { right: 1.25rem !important; }
.materials-toast--detail-offset.el-notification { right: calc(min(1120px, 86vw) + 1rem) !important; }
@media (max-width: 1200px) { .materials-toast--detail-offset.el-notification { right: 1rem !important; } }
</style>

<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { ElButton, ElUpload } from 'element-plus'
import type { UploadFile, UploadFiles } from 'element-plus'
import { listWorkspaceMaterialsRequest, uploadWorkspaceMaterialsRequest, type WorkspaceMaterialRecord } from '../api'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props { workspaceId: string }
const props = defineProps<Props>()
const emit = defineEmits<{ uploaded: [] }>()

type MaterialStatus = 'pending' | 'uploading' | 'uploaded' | 'failed'

interface MaterialItem {
  filename: string
  size: number
  path: string
  id: string
  sizeLabel: string
  status: MaterialStatus
  errorMessage: string
  retryable: boolean
  rawFile?: File
}

const materials = shallowRef<MaterialItem[]>([])
const materialsLoading = shallowRef(false)
const materialsError = shallowRef('')
const materialRevision = shallowRef(0)
const uploadSubmitting = shallowRef(false)
const pendingMaterialCount = computed(() => materials.value.filter((item) => item.status === 'pending').length)

watch(() => props.workspaceId, () => {
  materials.value = []
  materialsError.value = ''
  void loadMaterials()
}, { immediate: true })

function formatFileSize(size: number): string {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${Math.ceil(size / 1024)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

async function loadMaterials(): Promise<void> {
  const revision = materialRevision.value + 1
  materialRevision.value = revision
  materialsLoading.value = true
  materialsError.value = ''
  try {
    const records = await listWorkspaceMaterialsRequest(props.workspaceId)
    if (materialRevision.value !== revision) return
    const transient = materials.value.filter((item) => item.status !== 'uploaded' && item.rawFile)
    materials.value = [...records.map((record) => toUploadedMaterial(record)), ...transient]
  } catch (error) {
    if (materialRevision.value === revision) {
      materialsError.value = error instanceof Error ? error.message : t('ws.materialsLoadFailed')
    }
  } finally {
    if (materialRevision.value === revision) materialsLoading.value = false
  }
}

function toUploadedMaterial(record: WorkspaceMaterialRecord): MaterialItem {
  return {
    id: `uploaded-${record.filename}`,
    filename: record.filename,
    path: record.path,
    size: record.size,
    sizeLabel: formatFileSize(record.size),
    status: 'uploaded',
    errorMessage: '',
    retryable: false,
  }
}

function toPendingMaterial(uploadFile: UploadFile): MaterialItem | null {
  if (!uploadFile.raw) return null
  return {
    id: String(uploadFile.uid),
    filename: uploadFile.name,
    path: '',
    size: uploadFile.size ?? uploadFile.raw.size,
    sizeLabel: formatFileSize(uploadFile.size ?? uploadFile.raw.size),
    status: 'pending',
    errorMessage: '',
    retryable: true,
    rawFile: uploadFile.raw,
  }
}

function handleMaterialChange(_uploadFile: UploadFile, uploadFiles: UploadFiles): void {
  const knownIds = new Set(materials.value.map((item) => item.id))
  const additions = uploadFiles
    .filter((uploadFile) => uploadFile.status === 'ready' && !knownIds.has(String(uploadFile.uid)))
    .map(toPendingMaterial)
    .filter((item): item is MaterialItem => Boolean(item))
  if (additions.length) materials.value = [...materials.value, ...additions]
}

async function submitMaterials(): Promise<void> {
  if (uploadSubmitting.value) return
  const pending = materials.value.filter((item) => item.status === 'pending' && item.rawFile)
  if (!pending.length) return
  uploadSubmitting.value = true
  materials.value = materials.value.map((item) => pending.some((pendingItem) => pendingItem.id === item.id)
    ? { ...item, status: 'uploading', errorMessage: '' }
    : item)
  try {
    const response = await uploadWorkspaceMaterialsRequest(props.workspaceId, pending.map((item) => item.rawFile!))
    materialsError.value = ''
    applyUploadResults(pending, response.files)
  } catch (error) {
    const message = error instanceof Error ? error.message : t('ws.uploadFailed')
    materials.value = materials.value.map((item) => pending.some((pendingItem) => pendingItem.id === item.id)
      ? { ...item, status: 'failed', errorMessage: message, retryable: true }
      : item)
  } finally {
    uploadSubmitting.value = false
  }
}

function applyUploadResults(pending: MaterialItem[], results: Awaited<ReturnType<typeof uploadWorkspaceMaterialsRequest>>['files']): void {
  const pendingById = new Map(pending.map((item) => [item.id, item]))
  const resultQueues = new Map<string, typeof results>()
  results.forEach((result) => resultQueues.set(result.filename, [...(resultQueues.get(result.filename) ?? []), result]))
  let uploadedCount = 0
  materials.value = materials.value.map((item) => {
    const pendingItem = pendingById.get(item.id)
    if (!pendingItem) return item
    const result = resultQueues.get(pendingItem.filename)?.shift()
    if (!result) return { ...item, status: 'failed' as const, errorMessage: t('ws.uploadNoResult'), retryable: true }
    if (result.status === 'UPLOADED') uploadedCount += 1
    return {
      ...item,
      path: result.path ?? '',
      size: result.size,
      sizeLabel: formatFileSize(result.size),
      status: result.status === 'UPLOADED' ? 'uploaded' as const : 'failed' as const,
      errorMessage: result.message ?? '',
      retryable: result.retryable,
      rawFile: result.status === 'UPLOADED' ? undefined : item.rawFile,
    }
  })
  if (uploadedCount > 0) emit('uploaded')
}

async function retryMaterial(item: MaterialItem): Promise<void> {
  if (uploadSubmitting.value || !item.rawFile || !item.retryable) return
  uploadSubmitting.value = true
  materials.value = materials.value.map((current) => current.id === item.id
    ? { ...current, status: 'uploading', errorMessage: '' }
    : current)
  try {
    const response = await uploadWorkspaceMaterialsRequest(props.workspaceId, [item.rawFile])
    materialsError.value = ''
    applyUploadResults([item], response.files)
  } catch (error) {
    materials.value = materials.value.map((current) => current.id === item.id
      ? { ...current, status: 'failed', errorMessage: error instanceof Error ? error.message : t('ws.uploadFailed'), retryable: true }
      : current)
  } finally {
    uploadSubmitting.value = false
  }
}
</script>

<template>
  <section class="material-upload" :aria-label="t('ws.uploadAria')">
    <p class="material-upload__note">{{ t('ws.uploadNote') }}</p>
    <ElUpload
      class="material-dropzone"
      drag
      multiple
      :auto-upload="false"
      :show-file-list="false"
      :disabled="uploadSubmitting"
      :on-change="handleMaterialChange"
      data-testid="material-upload"
    >
      <span class="material-dropzone__icon" aria-hidden="true">＋</span>
      <strong>{{ t('ws.uploadDropTitle') }}</strong>
      <small>{{ t('ws.uploadDropHint') }}</small>
    </ElUpload>
    <p v-if="materialsLoading && !materials.length" class="material-status" role="status" aria-live="polite">{{ t('ws.materialsReading') }}</p>
    <div v-else-if="materialsError" class="material-status material-status--error" role="alert">
      <span>{{ materialsError }}</span>
      <ElButton link type="danger" :disabled="materialsLoading" data-testid="material-list-retry" @click="loadMaterials">{{ t('common.retry') }}</ElButton>
    </div>
    <div v-if="materials.length" class="material-list" data-testid="material-list" aria-live="polite">
      <div v-for="material in materials" :key="material.id" class="material-locked" :class="`is-${material.status}`">
        <div class="material-locked__file">
          <span class="material-file-icon" aria-hidden="true">DOC</span>
          <div>
            <strong>{{ material.filename }}</strong>
            <small>{{ material.sizeLabel }} · {{ material.status === 'uploaded' ? material.path : material.status === 'uploading' ? t('ws.uploading') : material.status === 'pending' ? t('ws.pendingUpload') : material.errorMessage }}</small>
          </div>
        </div>
        <div class="material-locked__actions">
          <span class="material-locked__badge">{{ material.status === 'uploaded' ? t('ws.uploaded') : material.status === 'uploading' ? t('ws.uploading') : material.status === 'pending' ? t('ws.pendingUpload') : t('ws.uploadFailedShort') }}</span>
          <ElButton v-if="material.status === 'failed' && material.retryable" link type="danger" :disabled="uploadSubmitting" :data-testid="`material-retry-${material.filename}`" @click="retryMaterial(material)">{{ t('common.retry') }}</ElButton>
        </div>
      </div>
    </div>
    <div v-if="pendingMaterialCount || uploadSubmitting" class="material-submit-row">
      <span class="material-submit-row__hint">{{ uploadSubmitting ? t('ws.uploadSubmitting') : t('ws.pendingFiles', { count: pendingMaterialCount }) }}</span>
      <ElButton data-testid="material-upload-submit" type="primary" :loading="uploadSubmitting" :disabled="uploadSubmitting" @click="submitMaterials">{{ t('ws.uploadSubmit') }}</ElButton>
    </div>
  </section>
</template>

<style lang="scss" scoped>
.material-upload { display: grid; gap: 0.7rem; }
.material-upload__note { margin: 0; color: var(--color-text-muted); font-size: 0.72rem; line-height: 1.5; }
.material-dropzone { display: block; width: 100%; }
.material-dropzone :deep(.el-upload) { width: 100%; }
.material-dropzone :deep(.el-upload-dragger) { display: grid; justify-items: center; gap: 0.35rem; width: 100%; padding: 1.2rem 1rem; border: 1.5px dashed var(--color-border-strong); border-radius: var(--radius-md); background: var(--color-surface); transition: border-color 160ms ease, background 160ms ease; }
.material-dropzone :deep(.el-upload-dragger:hover) { border-color: var(--color-accent); background: var(--color-accent-soft); }
.material-dropzone__icon { color: var(--color-accent); font-size: 1.2rem; }
.material-dropzone strong { color: var(--color-text-primary); font-size: 0.8rem; }
.material-dropzone small { color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.5; }
.material-locked { display: flex; align-items: center; justify-content: space-between; gap: 0.6rem; padding: 0.6rem 0.7rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.material-locked__file { display: flex; align-items: center; gap: 0.55rem; min-width: 0; }
.material-file-icon { display: grid; width: 1.8rem; height: 1.8rem; flex: 0 0 auto; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.52rem; font-weight: 800; }
.material-locked__file strong { display: block; overflow: hidden; color: var(--color-text-primary); font-size: 0.74rem; text-overflow: ellipsis; white-space: nowrap; }
.material-locked__file small { color: var(--color-text-muted); font-size: 0.62rem; }
.material-locked__actions { display: flex; align-items: center; gap: 0.35rem; flex: 0 0 auto; }
.material-locked__badge { flex: 0 0 auto; padding: 0.15rem 0.5rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.6rem; font-weight: 700; }
.material-locked.is-pending .material-locked__badge, .material-locked.is-uploading .material-locked__badge { background: var(--color-fill); color: var(--color-text-muted); }
.material-locked.is-failed { border-color: var(--color-danger-line); background: var(--color-danger-soft); }
.material-locked.is-failed .material-locked__badge { background: var(--color-danger-soft); color: var(--color-danger); }
.material-status { margin: 0; color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.5; }
.material-status--error { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; color: var(--color-danger); }
.material-list { display: grid; gap: 0.45rem; }
.material-submit-row { display: flex; align-items: center; justify-content: space-between; gap: 0.6rem; }
.material-submit-row__hint { color: var(--color-text-secondary); font-size: 0.68rem; }
</style>

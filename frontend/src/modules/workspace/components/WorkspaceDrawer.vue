<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElUpload } from 'element-plus'
import type { UploadFile, UploadFiles } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import WorkspaceSnapshotPanel from './WorkspaceSnapshotPanel.vue'
import WorkspaceSyncStatusPanel from './WorkspaceSyncStatusPanel.vue'
import WorkspaceTaskStatus from './WorkspaceTaskStatus.vue'
import WorkspaceVersionDrawer from './WorkspaceVersionDrawer.vue'
import { listWorkspaceMaterialsRequest, uploadWorkspaceMaterialsRequest, type WorkspaceMaterialRecord } from '../api'
import { useWorkspaceStore, workspaceStatusLabels } from '../stores/workspace.store'

interface Props {
  workspaceId: string
  zIndex?: number
}

const props = withDefaults(defineProps<Props>(), { zIndex: 40 })
const emit = defineEmits<{ close: []; deleted: [] }>()
const VERSION_DRAWER_Z_INDEX_OFFSET = 6

const router = useRouter()
const store = useWorkspaceStore()
const workspaceDetailState = computed(() => store.getWorkspaceDetailState(props.workspaceId))
const workspace = computed(() => workspaceDetailState.value.workspace ?? store.getWorkspaceById(props.workspaceId))
const workspaceLoadError = computed(() => workspaceDetailState.value.error)

const showDeleteConfirm = shallowRef(false)
const deleteReference = shallowRef<HTMLElement | null>(null)
const isDeleting = shallowRef(false)
const deleteError = shallowRef('')
const versionDrawerOpen = shallowRef(false)

interface SourceMaterial {
  filename: string
  size: number
  path: string
}

type MaterialStatus = 'pending' | 'uploading' | 'uploaded' | 'failed'

interface MaterialItem extends SourceMaterial {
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
const sourceMaterial = computed<SourceMaterial | null>(() => {
  const material = materials.value.find((item) => item.status === 'uploaded')
  return material ? { filename: material.filename, size: material.size, path: material.path } : null
})

watch(() => props.workspaceId, () => {
  versionDrawerOpen.value = false
  materials.value = []
  materialsError.value = ''
  void loadWorkspaceDetail()
  void loadMaterials()
})

async function loadWorkspaceDetail(): Promise<void> {
  await store.loadWorkspaceDetail(props.workspaceId)
}

onMounted(() => {
  void loadWorkspaceDetail()
  void loadMaterials()
})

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
      materialsError.value = error instanceof Error ? error.message : '资料列表加载失败，请重试。'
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
    const message = error instanceof Error ? error.message : '资料上传失败，请重试。'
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
  materials.value = materials.value.map((item) => {
    const pendingItem = pendingById.get(item.id)
    if (!pendingItem) return item
    const result = resultQueues.get(pendingItem.filename)?.shift()
    if (!result) return { ...item, status: 'failed', errorMessage: '服务端未返回该文件结果，请重试。', retryable: true }
    return {
      ...item,
      path: result.path ?? '',
      size: result.size,
      sizeLabel: formatFileSize(result.size),
      status: result.status === 'UPLOADED' ? 'uploaded' : 'failed',
      errorMessage: result.message ?? '',
      retryable: result.retryable,
      rawFile: result.status === 'UPLOADED' ? undefined : item.rawFile,
    }
  })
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
      ? { ...current, status: 'failed', errorMessage: error instanceof Error ? error.message : '资料上传失败，请重试。', retryable: true }
      : current)
  } finally {
    uploadSubmitting.value = false
  }
}

async function startRequirementConversion(): Promise<void> {
  if (!workspace.value || !sourceMaterial.value) return
  emit('close')
  await router.push({
    path: `/workspaces/${workspace.value.id}/delivery`,
    query: { material: sourceMaterial.value.filename },
  })
}

function requestDeleteWorkspace(event: MouseEvent): void {
  showDeleteConfirm.value = true
  deleteReference.value = event.currentTarget as HTMLElement
}

function closeDeleteWorkspaceConfirm(): void {
  showDeleteConfirm.value = false
  deleteReference.value = null
}

async function deleteCurrentWorkspace(): Promise<void> {
  if (!workspace.value) return
  isDeleting.value = true
  deleteError.value = ''
  try {
    await store.deleteWorkspace(workspace.value.id)
    showDeleteConfirm.value = false
    emit('deleted')
    emit('close')
  } catch (error) {
    deleteError.value = error instanceof Error ? error.message : '删除工作区失败，请重试。'
  } finally {
    isDeleting.value = false
  }
}

/**
 * 打开当前工作区的版本管理抽屉。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function openVersionDrawer(): void {
  versionDrawerOpen.value = true
}
</script>

<template>
  <AppDrawer
    v-if="workspace"
    eyebrow="WORKSPACE"
    :title="workspace.name"
    width="30rem"
    :z-index="zIndex"
    :aria-label="`${workspace.name}详情`"
    data-testid="workspace-drawer"
    @close="emit('close')"
  >
    <template #title>
      <div class="workspace-drawer__title">
        <span class="status-dot" :class="`is-${workspace.status}`" aria-hidden="true"></span>
        <h2>{{ workspace.name }}</h2>
      </div>
      <p class="workspace-drawer__sub">{{ workspace.projectName }} · {{ workspaceStatusLabels[workspace.status] }}</p>
    </template>

    <div class="workspace-drawer__actions">
        <RouterLink class="workspace-drawer__action workspace-drawer__action--primary" :to="`/workspaces/${workspace.id}/session`" @click="emit('close')">进入会话 ↗</RouterLink>
        <RouterLink v-if="workspace.type === 'git'" class="workspace-drawer__action" :to="`/workspaces/${workspace.id}/coding`" @click="emit('close')">Coding 工作台 ↗</RouterLink>
      </div>

      <div class="workspace-drawer__content">
        <dl class="context-list">
          <div><dt>物理路径</dt><dd><code>{{ workspace.path }}</code></dd></div>
          <div><dt>Git 分支</dt><dd>{{ workspace.branch }}</dd></div>
          <div><dt>标签</dt><dd class="tag-list"><span v-for="tag in workspace.tags" :key="tag">{{ tag }}</span><span v-if="!workspace.tags.length">未设置</span></dd></div>
          <div><dt>更新</dt><dd>{{ workspace.updatedAt }}</dd></div>
        </dl>

        <section class="drawer-section" aria-labelledby="drawer-material-title">
          <div class="drawer-section__heading">
            <h3 id="drawer-material-title">原始需求材料</h3>
            <span class="drawer-section__note">统一保存到 references/raw/</span>
          </div>
          <ElUpload
            class="material-dropzone"
            drag
            multiple
            :auto-upload="false"
            :show-file-list="false"
            :disabled="uploadSubmitting"
            accept=".md,.txt,.pdf,.doc,.docx"
            :on-change="handleMaterialChange"
            data-testid="material-upload"
          >
            <span class="material-dropzone__icon" aria-hidden="true">＋</span>
            <strong>选择原始需求文档</strong>
            <small>支持多选或拖拽文件。文件会写入本工作区的 references/raw/。</small>
          </ElUpload>
          <p v-if="materialsLoading && !materials.length" class="material-status" role="status" aria-live="polite">正在读取已上传资料…</p>
          <div v-else-if="materialsError" class="material-status material-status--error" role="alert">
            <span>{{ materialsError }}</span>
            <ElButton link type="danger" :disabled="materialsLoading" data-testid="material-list-retry" @click="loadMaterials">重试</ElButton>
          </div>
          <div v-if="materials.length" class="material-list" data-testid="material-list" aria-live="polite">
            <div v-for="material in materials" :key="material.id" class="material-locked" :class="`is-${material.status}`">
              <div class="material-locked__file">
                <span class="material-file-icon" aria-hidden="true">DOC</span>
                <div>
                  <strong>{{ material.filename }}</strong>
                  <small>{{ material.sizeLabel }} · {{ material.status === 'uploaded' ? material.path : material.status === 'uploading' ? '上传中…' : material.status === 'pending' ? '待上传' : material.errorMessage }}</small>
                </div>
              </div>
              <div class="material-locked__actions">
                <span class="material-locked__badge">{{ material.status === 'uploaded' ? '已上传' : material.status === 'uploading' ? '上传中' : material.status === 'pending' ? '待上传' : '上传失败' }}</span>
                <ElButton v-if="material.status === 'failed' && material.retryable" link type="danger" :disabled="uploadSubmitting" :data-testid="`material-retry-${material.filename}`" @click="retryMaterial(material)">重试</ElButton>
              </div>
            </div>
          </div>
          <div v-if="pendingMaterialCount || uploadSubmitting" class="material-submit-row">
            <span class="material-submit-row__hint">{{ uploadSubmitting ? '正在上传资料…' : `待上传 ${pendingMaterialCount} 个文件` }}</span>
            <ElButton class="drawer-section__convert" data-testid="material-upload-submit" type="primary" :loading="uploadSubmitting" :disabled="uploadSubmitting" @click="submitMaterials">上传资料</ElButton>
          </div>
          <ElButton class="drawer-section__convert" data-testid="convert-requirement" type="primary" :disabled="!sourceMaterial || uploadSubmitting" @click="startRequirementConversion">转换需求文档 →</ElButton>
        </section>

        <WorkspaceTaskStatus :workspace-id="workspace.id" />
        <WorkspaceSyncStatusPanel :workspace-id="workspace.id" @open-versions="openVersionDrawer" />
        <WorkspaceSnapshotPanel :workspace-id="workspace.id" />

        <section class="drawer-danger">
          <div>
            <h3>删除工作区</h3>
            <p>删除后将移除工作区记录与快照，物理路径需要由管理员按策略清理。</p>
          </div>
          <ElButton class="drawer-danger__action" data-testid="drawer-delete-workspace" @click="requestDeleteWorkspace">删除</ElButton>
        </section>
      </div>

    <ActionConfirmPopover
      :open="showDeleteConfirm"
      :reference="deleteReference"
      title="确认删除工作区？"
      :description="`这会从平台中移除工作区“${workspace.name}”的记录和快照，操作不可撤销。`"
      :submitting="isDeleting"
      :error="deleteError"
      danger
      @close="closeDeleteWorkspaceConfirm"
      @confirm="deleteCurrentWorkspace"
    />

    <WorkspaceVersionDrawer
      v-if="versionDrawerOpen"
      :workspace-id="workspace.id"
      :z-index="zIndex + VERSION_DRAWER_Z_INDEX_OFFSET"
      @close="versionDrawerOpen = false"
    />
  </AppDrawer>

  <AppDrawer v-else eyebrow="WORKSPACE" title="工作区" data-testid="workspace-drawer" @close="emit('close')">
    <div v-if="workspaceDetailState.loading" class="workspace-drawer__missing">
      <ListSkeleton variant="row" :count="3" />
    </div>
    <div v-else-if="workspaceLoadError" class="workspace-drawer__missing">
      <strong>{{ workspaceLoadError }}</strong>
      <ElButton type="primary" @click="loadWorkspaceDetail">重试</ElButton>
    </div>
    <div v-else class="workspace-drawer__missing">
      <strong>工作区不存在或已被移除</strong>
      <ElButton @click="emit('close')">关闭</ElButton>
    </div>
  </AppDrawer>
</template>

<style lang="scss" scoped>
.workspace-drawer__title {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.workspace-drawer__title h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.05rem;
}

.status-dot {
  width: 0.55rem;
  height: 0.55rem;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-text-muted);
}

.status-dot.is-ready { background: var(--color-accent); }
.status-dot.is-running { background: var(--color-warning); box-shadow: 0 0 0 0.2rem var(--color-warning-soft); }

.workspace-drawer__sub {
  margin: 0.35rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.workspace-drawer__actions {
  display: flex;
  gap: 0.5rem;
}

.workspace-drawer__action {
  flex: 1;
  padding: 0.55rem 0.7rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  color: var(--color-text-secondary);
  font-size: 0.74rem;
  font-weight: 800;
  text-align: center;
  text-decoration: none;
}

.workspace-drawer__action--primary {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.workspace-drawer__content {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 0.9rem;
}

.context-list {
  display: grid;
  margin: 0;
}

.context-list > div {
  display: grid;
  grid-template-columns: 5rem minmax(0, 1fr);
  gap: 0.8rem;
  padding: 0.55rem 0;
  border-bottom: 1px solid var(--color-fill);
}

.context-list dt { color: var(--color-text-muted); font-size: 0.68rem; }
.context-list dd { margin: 0; overflow-wrap: anywhere; color: var(--color-text-secondary); font-size: 0.72rem; }
.context-list code { font-size: 0.66rem; }

.tag-list { display: flex; flex-wrap: wrap; gap: 0.3rem; }
.tag-list span { padding: 0.15rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-size: 0.62rem; }

.drawer-section {
  display: grid;
  gap: 0.6rem;
  padding: 0.85rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.drawer-section__heading {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 0.6rem;
}

.drawer-section__heading h3,
.drawer-danger h3 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.82rem;
}

.drawer-section__note { color: var(--color-text-muted); font-size: 0.62rem; }

.material-dropzone { display: block; width: 100%; }
.material-dropzone :deep(.el-upload) { width: 100%; }
.material-dropzone :deep(.el-upload-dragger) {
  display: grid;
  justify-items: center;
  gap: 0.35rem;
  width: 100%;
  padding: 1rem;
  border: 1.5px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  background: transparent;
  transition: border-color 160ms ease, background 160ms ease;
}
.material-dropzone :deep(.el-upload-dragger:hover) { border-color: var(--color-accent); background: var(--color-accent-soft); }
.material-dropzone__icon { color: var(--color-accent); font-size: 1.1rem; }
.material-dropzone strong { color: var(--color-text-primary); font-size: 0.76rem; }
.material-dropzone small { color: var(--color-text-muted); font-size: 0.64rem; line-height: 1.5; }

.material-locked {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.6rem;
  padding: 0.6rem 0.7rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
}

.material-locked__file { display: flex; align-items: center; gap: 0.55rem; min-width: 0; }
.material-file-icon { display: grid; width: 1.8rem; height: 1.8rem; flex: 0 0 auto; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.52rem; font-weight: 800; }
.material-locked__file strong { display: block; overflow: hidden; color: var(--color-text-primary); font-size: 0.74rem; text-overflow: ellipsis; white-space: nowrap; }
.material-locked__file small { color: var(--color-text-muted); font-size: 0.62rem; }
.material-locked__actions { display: flex; align-items: center; gap: 0.35rem; flex: 0 0 auto; }
.material-locked__badge { flex: 0 0 auto; padding: 0.15rem 0.5rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.6rem; font-weight: 700; }
.material-locked.is-pending .material-locked__badge,
.material-locked.is-uploading .material-locked__badge { background: var(--color-fill); color: var(--color-text-muted); }
.material-locked.is-failed { border-color: var(--color-danger-line); background: var(--color-danger-soft); }
.material-locked.is-failed .material-locked__badge { background: var(--color-danger-soft); color: var(--color-danger); }

.material-status { margin: 0; color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.5; }
.material-status--error { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; color: var(--color-danger); }
.material-list { display: grid; gap: 0.45rem; }
.material-submit-row { display: flex; align-items: center; justify-content: space-between; gap: 0.6rem; }
.material-submit-row__hint { color: var(--color-text-secondary); font-size: 0.68rem; }

.drawer-section__convert { justify-self: end; }

.drawer-danger {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
  padding: 0.85rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-md);
  background: var(--color-danger-soft);
}

.drawer-danger p { margin: 0.3rem 0 0; color: var(--color-text-secondary); font-size: 0.66rem; line-height: 1.5; }
.drawer-danger__action { flex: 0 0 auto; border-color: var(--color-danger-line); color: var(--color-danger); }

.workspace-drawer__missing {
  display: grid;
  flex: 1;
  gap: 0.75rem;
  place-content: center;
  justify-items: center;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
}
</style>

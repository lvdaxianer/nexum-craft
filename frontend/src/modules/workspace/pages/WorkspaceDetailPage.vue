<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElMessage } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import { useWorkspaceStore, workspaceStatusLabels } from '../stores/workspace.store'
import WorkspaceSnapshotPanel from '../components/WorkspaceSnapshotPanel.vue'
import WorkspaceTaskStatus from '../components/WorkspaceTaskStatus.vue'

const route = useRoute()
const router = useRouter()
const store = useWorkspaceStore()
const workspace = computed(() => store.getWorkspaceById(String(route.params.id)))
const showDeleteConfirm = shallowRef(false)
const deleteReference = shallowRef<HTMLElement | null>(null)
const isDeleting = shallowRef(false)
const deleteError = shallowRef('')
interface SourceMaterial {
  name: string
  sizeLabel: string
}

const materialStorageKey = `nexum-craft.workspace-material.${String(route.params.id)}`
const materialInput = shallowRef<HTMLInputElement | null>(null)
const sourceMaterial = shallowRef<SourceMaterial | null>(readStoredMaterial())
onMounted(() => { void store.loadWorkspaces() })

function readStoredMaterial(): SourceMaterial | null {
  const stored = window.localStorage.getItem(materialStorageKey)
  if (!stored) return null
  try {
    return JSON.parse(stored) as SourceMaterial
  } catch {
    window.localStorage.removeItem(materialStorageKey)
    return null
  }
}

function openMaterialPicker(): void {
  materialInput.value?.click()
}

function formatFileSize(size: number): string {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${Math.ceil(size / 1024)} KB`
  return `${(size / (1024 * 1024)).toFixed(1)} MB`
}

function handleMaterialUpload(event: Event): void {
  if (sourceMaterial.value) return
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return

  const material = { name: file.name, sizeLabel: formatFileSize(file.size) }
  sourceMaterial.value = material
  window.localStorage.setItem(materialStorageKey, JSON.stringify(material))
  input.value = ''
  ElMessage.success('原始需求材料已上传并锁定')
}

async function startRequirementConversion(): Promise<void> {
  if (!workspace.value || !sourceMaterial.value) return
  await router.push({
    path: `/workspaces/${workspace.value.id}/delivery`,
    query: { material: sourceMaterial.value.name },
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

async function deleteCurrentWorkspace() {
  if (!workspace.value) return
  isDeleting.value = true
  deleteError.value = ''
  try {
    await store.deleteWorkspace(workspace.value.id)
    await router.push('/workspaces')
  } catch (error) {
    deleteError.value = error instanceof Error ? error.message : '删除工作区失败，请重试。'
  } finally {
    isDeleting.value = false
  }
}
</script>

<template>
  <div v-if="workspace" class="workspace-detail-page">
    <RouterLink class="back-link" to="/workspaces">← 返回工作区</RouterLink>

    <section class="workspace-hero">
      <div>
        <p class="workspace-hero__eyebrow">WORKSPACE / PHYSICAL ISOLATION</p>
        <div class="workspace-title-row">
          <span class="status-dot" :class="`is-${workspace.status}`" aria-hidden="true"></span>
          <h1>{{ workspace.name }}</h1>
        </div>
        <p>{{ workspace.projectName }} · {{ workspaceStatusLabels[workspace.status] }}</p>
      </div>
      <RouterLink class="coding-action" :to="`/workspaces/${workspace.id}/coding`">进入 Coding 工作台 <span aria-hidden="true">↗</span></RouterLink>
    </section>

    <section class="workspace-detail-grid" aria-label="工作区详情">
      <article class="detail-card detail-card--wide">
        <span class="detail-card__kicker">PHYSICAL PATH</span>
        <code>{{ workspace.path }}</code>
        <p>所有文件、上传资源和终端操作都限制在该工作区路径范围内。</p>
      </article>
      <article class="detail-card">
        <span class="detail-card__kicker">GIT CONTEXT</span>
        <strong class="branch-value">{{ workspace.branch }}</strong>
        <p>{{ workspace.type === 'git' ? '当前工作区绑定独立 Git 分支。' : '该工作区不使用 Git 分支。' }}</p>
      </article>
    </section>

    <section class="requirement-panel" aria-labelledby="requirement-material-title">
      <div class="panel-heading">
        <div>
          <span class="detail-card__kicker">REQUIREMENT INTAKE</span>
          <h2 id="requirement-material-title">原始需求材料</h2>
        </div>
        <span class="material-policy">每个工作区只能上传一次</span>
      </div>
      <div class="requirement-panel__body">
        <label v-if="!sourceMaterial" class="material-dropzone">
          <input
            ref="materialInput"
            data-testid="material-upload"
            type="file"
            accept=".md,.txt,.pdf,.doc,.docx"
            @change="handleMaterialUpload"
          />
          <span class="material-dropzone__icon" aria-hidden="true">＋</span>
          <strong>上传原始需求文档</strong>
          <small>支持 Markdown、TXT、PDF、Word。上传后会锁定为本空间的初始依据。</small>
          <ElButton type="primary" plain @click.prevent="openMaterialPicker">选择文件</ElButton>
        </label>
        <div v-else class="material-locked">
          <div class="material-locked__file">
            <span class="material-file-icon" aria-hidden="true">DOC</span>
            <div><strong>{{ sourceMaterial.name }}</strong><small>{{ sourceMaterial.sizeLabel }} · 已锁定为初始依据</small></div>
          </div>
          <span class="material-locked__badge">已上传</span>
        </div>
        <div class="requirement-panel__action">
          <p>先上传材料，再和 Agent 对话提炼需求、确认范围并生成 PRD。</p>
          <ElButton data-testid="convert-requirement" type="primary" :disabled="!sourceMaterial" @click="startRequirementConversion">转换需求文档 →</ElButton>
        </div>
      </div>
    </section>

    <section class="workspace-panel">
      <div class="panel-heading">
        <div>
          <span class="detail-card__kicker">WORKSPACE CONTEXT</span>
          <h2>工作区信息</h2>
        </div>
        <span class="updated-at">更新于 {{ workspace.updatedAt }}</span>
      </div>
      <dl class="context-list">
        <div><dt>所属项目</dt><dd><RouterLink :to="`/projects/${workspace.projectId}`">{{ workspace.projectName }}</RouterLink></dd></div>
        <div><dt>工作区标签</dt><dd class="tag-list"><span v-for="tag in workspace.tags" :key="tag">{{ tag }}</span></dd></div>
      </dl>
    </section>

    <WorkspaceTaskStatus :workspace-id="workspace.id" />

    <WorkspaceSnapshotPanel :workspace-id="workspace.id" />

    <section class="danger-zone">
      <div>
        <span class="detail-card__kicker">DANGER ZONE</span>
        <h2>删除工作区</h2>
        <p>删除后将移除工作区记录与快照，物理路径需要由管理员按策略清理。</p>
      </div>
      <ElButton class="danger-zone__action" @click="requestDeleteWorkspace">删除工作区</ElButton>
    </section>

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
  </div>

  <section v-else class="empty-state">
    <span class="detail-card__kicker">WORKSPACE NOT FOUND</span>
    <strong>工作区不存在或已被移除</strong>
    <RouterLink class="coding-action" to="/workspaces">返回工作区列表</RouterLink>
  </section>
</template>

<style lang="scss" scoped>
.workspace-detail-page { display: grid; gap: 1.25rem; }
.back-link { width: fit-content; color: var(--color-text-muted); font-size: 0.75rem; text-decoration: none; }
.back-link:hover { color: var(--color-accent); }
.workspace-hero, .detail-card, .workspace-panel { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.workspace-hero { display: flex; align-items: end; justify-content: space-between; gap: 1.25rem; padding: clamp(1.25rem, 4vw, 2.25rem); background: linear-gradient(135deg, var(--color-cool-soft), var(--color-surface) 52%); }
.workspace-hero__eyebrow, .detail-card__kicker { margin: 0; color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.workspace-title-row { display: flex; align-items: center; gap: 0.7rem; }
.workspace-title-row h1 { margin: 0.65rem 0 0; color: var(--color-text-primary); font-size: clamp(1.55rem, 3.5vw, 2.1rem); letter-spacing: -0.07em; }
.workspace-hero p:last-child { margin: 0.65rem 0 0; color: var(--color-text-secondary); }
.status-dot { width: 0.65rem; height: 0.65rem; margin-top: 0.8rem; border-radius: 50%; background: var(--color-text-muted); }
.status-dot.is-ready { background: var(--color-accent); }
.status-dot.is-running { background: var(--color-warning); box-shadow: 0 0 0 0.24rem var(--color-warning-soft); }
.coding-action { flex: 0 0 auto; padding: 0.8rem 1rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-md); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.78rem; font-weight: 800; text-decoration: none; }
.coding-action:hover { background: var(--color-accent-soft-strong); }
.workspace-detail-grid { display: grid; grid-template-columns: minmax(0, 1.5fr) minmax(15rem, 0.8fr); gap: 0.85rem; }
.detail-card { padding: 1.15rem; }
.detail-card code { display: block; margin-top: 1rem; overflow-wrap: anywhere; color: var(--color-text-primary); font-family: 'SFMono-Regular', Consolas, monospace; font-size: 0.82rem; line-height: 1.6; }
.detail-card p { color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }
.branch-value { display: block; margin-top: 1rem; overflow-wrap: anywhere; color: var(--color-text-primary); font-size: 1.1rem; }
.workspace-panel { padding: 1.15rem; }
.requirement-panel { overflow: hidden; border: 1px solid var(--color-accent-line); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: var(--shadow-panel), var(--highlight-panel); }
.requirement-panel .panel-heading { padding: 1.15rem; background: var(--color-accent-soft); }
.material-policy { color: var(--color-text-muted); font-size: .68rem; }
.requirement-panel__body { display: grid; grid-template-columns: minmax(0, 1fr) minmax(15rem, .65fr); gap: 1rem; padding: 1.15rem; }
.material-dropzone { display: grid; justify-items: start; gap: .4rem; padding: 1rem; border: 1px dashed var(--color-accent-line); border-radius: var(--radius-md); background: var(--color-surface-inset); cursor: pointer; }
.material-dropzone input { position: absolute; width: 1px; height: 1px; opacity: 0; pointer-events: none; }
.material-dropzone__icon { display: grid; width: 2rem; height: 2rem; place-items: center; border-radius: 50%; background: var(--color-accent-soft-strong); color: var(--color-accent); font-size: 1.2rem; }
.material-dropzone strong, .material-locked__file strong { color: var(--color-text-primary); font-size: .8rem; }
.material-dropzone small, .material-locked__file small { color: var(--color-text-muted); font-size: .68rem; line-height: 1.5; }
.material-dropzone .el-button { margin-top: .35rem; }
.material-locked { display: flex; align-items: center; justify-content: space-between; gap: 1rem; min-height: 6.2rem; padding: 1rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.material-locked__file { display: flex; align-items: center; gap: .65rem; min-width: 0; }
.material-locked__file div { min-width: 0; }
.material-locked__file strong { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.material-file-icon { display: grid; flex: 0 0 2.1rem; width: 2.1rem; height: 2.35rem; place-items: center; border-radius: .3rem; background: var(--color-accent-soft-strong); color: var(--color-accent); font-size: .5rem; font-weight: 900; }
.material-locked__badge { flex: 0 0 auto; padding: .35rem .5rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: .62rem; font-weight: 800; }
.requirement-panel__action { display: grid; align-content: center; justify-items: start; gap: .6rem; padding: .8rem; border-left: 1px solid var(--color-border); }
.requirement-panel__action p { margin: 0; color: var(--color-text-secondary); font-size: .72rem; line-height: 1.6; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding-bottom: 0.85rem; border-bottom: 1px solid var(--color-border); }
.panel-heading h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.1rem; }
.updated-at { color: var(--color-text-muted); font-size: 0.72rem; }
.context-list { margin: 0; }
.context-list > div { display: grid; grid-template-columns: 8rem minmax(0, 1fr); gap: 1rem; padding: 0.95rem 0; border-bottom: 1px solid var(--color-fill); }
.context-list > div:last-child { border-bottom: 0; }
.context-list dt { color: var(--color-text-muted); font-size: 0.75rem; }
.context-list dd { margin: 0; color: var(--color-text-secondary); font-size: 0.78rem; }
.context-list a { color: var(--color-accent); text-decoration: none; }
.tag-list { display: flex; flex-wrap: wrap; gap: 0.4rem; }
.tag-list span { padding: 0.25rem 0.5rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-secondary); font-size: 0.68rem; }
.empty-state { display: grid; place-items: center; gap: 0.45rem; min-height: 20rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); color: var(--color-text-secondary); text-align: center; }
.empty-state strong { color: var(--color-text-primary); }
.empty-state .coding-action { margin-top: 0.75rem; }
.danger-zone { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding: 1.15rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-lg); background: var(--color-danger-soft); }
.danger-zone h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1rem; }
.danger-zone p { margin: 0.5rem 0 0; color: var(--color-text-secondary); font-size: 0.75rem; line-height: 1.6; }
.danger-zone__action { flex: 0 0 auto; padding: 0.7rem 0.85rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-md); background: transparent; color: var(--color-danger); font-size: 0.75rem; font-weight: 800; }
.danger-zone__action:hover { background: var(--color-danger-soft); border-color: var(--color-danger); color: var(--color-danger); }
@media (max-width: 48rem) {
  .workspace-hero { align-items: stretch; flex-direction: column; }
  .coding-action { text-align: center; }
  .workspace-detail-grid { grid-template-columns: 1fr; }
  .danger-zone { align-items: stretch; flex-direction: column; }
  .requirement-panel__body { grid-template-columns: 1fr; }
  .requirement-panel__action { border-top: 1px solid var(--color-border); border-left: 0; }
}
@media (max-width: 40rem) {
  .context-list > div { grid-template-columns: 1fr; gap: 0.35rem; }
  .updated-at { display: none; }
}
</style>

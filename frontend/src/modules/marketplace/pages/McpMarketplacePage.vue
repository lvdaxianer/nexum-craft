<script setup lang="ts">
import { computed, onMounted, shallowRef, useTemplateRef } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElForm, ElIcon, ElInput, ElMessage, ElMessageBox, ElUpload } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import type { UploadFile, UploadRawFile } from 'element-plus'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { notifyError } from '@/utils/notify'
import { useI18n } from '@/i18n'
import { useMarketplaceStore } from '../stores/marketplace.store'
import { buildMcpExamples } from '../mcp-examples'
import type { McpReviewDecision, McpReviewStatus, McpResource } from '../mcp.types'

const { t } = useI18n()
const store = useMarketplaceStore()
const { mcpState, mcpError, mcpLoading, mcpPendingActions, mcpUploadPending } = storeToRefs(store)

type StatusFilter = 'ALL' | McpReviewStatus
const statusOptions: Array<{ value: StatusFilter; label: string }> = [
  { value: 'ALL', label: t('mk.mcpAll') }, { value: 'PENDING', label: t('mk.mcpPending') },
  { value: 'APPROVED', label: t('mk.mcpApproved') }, { value: 'DISABLED', label: t('mk.mcpDisabled') },
  { value: 'REJECTED', label: t('mk.mcpRejected') },
]
const activeStatus = shallowRef<StatusFilter>('ALL')
const uploadOpen = shallowRef(false)
const selectedFile = shallowRef<File | null>(null)
const uploadError = shallowRef('')
const reviewTargetId = shallowRef<string | null>(null)
const reviewDecision = shallowRef<McpReviewDecision>('APPROVE')
const reviewComment = shallowRef('')
const reviewError = shallowRef('')
const MAX_MCP_FILE_BYTES = 256 * 1024
const uploadRef = useTemplateRef<{ clearFiles: () => void; handleStart: (rawFile: UploadRawFile) => void }>('uploadRef')
const examplePresets = computed(() => buildMcpExamples(t))
const activeExampleId = shallowRef('playwright-headless')
const activeExample = computed(() => examplePresets.value.find((item) => item.id === activeExampleId.value) ?? examplePresets.value[0])
const reviewTarget = computed(() => reviewTargetId.value ? store.findMcp(reviewTargetId.value) : undefined)
const isReviewSubmitting = computed(() => reviewTarget.value ? Boolean(mcpPendingActions.value[reviewTarget.value.id]) : false)

onMounted(() => { void loadCurrentStatus() })

function statusLabel(status: McpReviewStatus): string { return t(`mk.mcp${status.charAt(0)}${status.slice(1).toLowerCase()}`) }
function transportLabel(resource: McpResource): string { return resource.transport === 'STDIO' ? t('mk.mcpTransportStdio') : t('mk.mcpTransportHttp') }
function isGlobalAvailable(resource: McpResource): boolean { return resource.status === 'APPROVED' && resource.enabled }
async function loadCurrentStatus(): Promise<void> { await store.loadMcps(activeStatus.value === 'ALL' ? {} : { status: activeStatus.value }) }
async function selectStatus(status: StatusFilter): Promise<void> { if (activeStatus.value === status) return; activeStatus.value = status; await loadCurrentStatus() }

function openUpload(): void { uploadError.value = ''; selectedFile.value = null; uploadRef.value?.clearFiles(); uploadOpen.value = true }
function closeUpload(): void { if (mcpUploadPending.value) return; uploadOpen.value = false; selectedFile.value = null; uploadError.value = ''; uploadRef.value?.clearFiles() }
function handleFileChange(uploadFile: UploadFile): void {
  const file = uploadFile.raw ?? null
  const extension = file?.name.toLowerCase().split('.').pop()
  if (file && !['json', 'yaml', 'yml'].includes(extension ?? '')) { selectedFile.value = null; uploadError.value = t('mk.mcpFileTypeInvalid'); uploadRef.value?.clearFiles(); return }
  if (file && file.size > MAX_MCP_FILE_BYTES) { selectedFile.value = null; uploadError.value = t('mk.mcpFileTooLarge'); uploadRef.value?.clearFiles(); return }
  selectedFile.value = file
  uploadError.value = ''
}
function handleFileExceed(files: File[]): void {
  uploadRef.value?.clearFiles()
  if (files[0]) uploadRef.value?.handleStart(files[0] as UploadRawFile)
}
function removeSelectedFile(): void { selectedFile.value = null; uploadError.value = ''; uploadRef.value?.clearFiles() }
function useExample(): void {
  const example = activeExample.value
  if (!example) return
  const file = new File([example.content], example.filename, { type: example.format === 'JSON' ? 'application/json' : 'application/yaml' })
  uploadRef.value?.clearFiles()
  selectedFile.value = file
  uploadError.value = ''
  ElMessage.success(t('mk.mcpExampleApplied'))
}
async function copyExample(): Promise<void> {
  const example = activeExample.value
  if (!example) return
  try { await navigator.clipboard.writeText(example.content); ElMessage.success(t('mk.mcpExampleCopied')) }
  catch { notifyError(t('mk.copyFailed')) }
}
function formatFileSize(size: number): string {
  if (size < 1024) return `${size} B`
  return `${Math.max(1, Math.round(size / 1024))} KB`
}

async function submitUpload(): Promise<void> {
  if (!selectedFile.value) { uploadError.value = t('mk.mcpChooseFile'); return }
  uploadError.value = ''
  try {
    await store.uploadMcp(selectedFile.value)
    closeUpload(); activeStatus.value = 'PENDING'; await loadCurrentStatus(); ElMessage.success(t('mk.mcpUploaded'))
  } catch (error) { uploadError.value = error instanceof Error ? error.message : t('mk.mcpUploadFailed'); notifyError(uploadError.value) }
}

function openReview(resource: McpResource, decision: McpReviewDecision): void { reviewTargetId.value = resource.id; reviewDecision.value = decision; reviewComment.value = ''; reviewError.value = '' }
function closeReview(): void { if (isReviewSubmitting.value) return; reviewTargetId.value = null; reviewError.value = '' }
async function submitReview(): Promise<void> {
  const target = reviewTarget.value
  if (!target) return
  if (reviewDecision.value === 'REJECT' && !reviewComment.value.trim()) { reviewError.value = t('mk.mcpRejectCommentRequired'); return }
  reviewError.value = ''
  try {
    await store.reviewMcp(target.id, { decision: reviewDecision.value, comment: reviewComment.value.trim() || undefined, resourceLockVersion: target.resourceLockVersion })
    closeReview(); await loadCurrentStatus(); ElMessage.success(reviewDecision.value === 'APPROVE' ? t('mk.mcpApprovedToast') : t('mk.mcpRejectedToast'))
  } catch (error) { reviewError.value = error instanceof Error ? error.message : t('mk.mcpReviewFailed'); notifyError(reviewError.value) }
}

async function toggleEnabled(resource: McpResource): Promise<void> {
  try { const nextEnabled = !resource.enabled; await store.setMcpEnabled(resource.id, { enabled: nextEnabled, resourceLockVersion: resource.resourceLockVersion }); ElMessage.success(nextEnabled ? t('mk.mcpEnabledToast') : t('mk.mcpDisabledToast')) }
  catch (error) { notifyError(error instanceof Error ? error.message : t('mk.mcpToggleFailed')) }
}

async function remove(resource: McpResource): Promise<void> {
  try {
    await ElMessageBox.confirm(t('mk.mcpDeleteDesc'), t('mk.mcpDeleteTitle'), { type: 'warning', confirmButtonText: t('common.confirm'), cancelButtonText: t('common.cancel') })
    await store.removeMcp(resource.id); ElMessage.success(t('mk.mcpDeleted'))
  } catch (error) { if (error === 'cancel' || error === 'close') return; notifyError(error instanceof Error ? error.message : t('mk.mcpDeleteFailed')) }
}
</script>

<template>
  <section class="resource-view" data-testid="mcp-marketplace-page">
    <div class="resource-view__heading"><div><span class="resource-kicker">MCP MARKETPLACE</span><h2>{{ t('mk.mcpTitle') }}</h2><p>{{ t('mk.mcpDesc') }}</p></div><div class="resource-view__heading-actions"><span class="resource-view__policy">{{ t('mk.mcpGlobalPolicy') }}</span><ElButton type="primary" data-testid="mcp-upload-button" @click="openUpload">{{ t('mk.mcpUpload') }}</ElButton></div></div>
    <div class="status-tabs" role="tablist" :aria-label="t('mk.mcpStatusFilterAria')"><button v-for="option in statusOptions" :key="option.value" type="button" role="tab" :aria-selected="activeStatus === option.value" :class="{ 'is-active': activeStatus === option.value }" :data-testid="`mcp-status-${option.value.toLowerCase()}`" @click="selectStatus(option.value)">{{ option.label }}</button></div>
    <div v-if="mcpError" class="resource-error" role="alert" data-testid="mcp-load-error"><span>{{ mcpError }}</span><ElButton text type="primary" data-testid="mcp-retry-button" @click="loadCurrentStatus">{{ t('mk.mcpRetry') }}</ElButton></div>
    <ListSkeleton v-else-if="mcpLoading && !mcpState.length" :rows="3" />
    <ListEmpty v-else-if="!mcpState.length" :title="t('mk.mcpEmpty')" :description="t('mk.mcpEmptyDesc')"><ElButton type="primary" @click="openUpload">{{ t('mk.mcpUpload') }}</ElButton></ListEmpty>
    <div v-else class="resource-grid" :aria-busy="mcpLoading">
      <article v-for="mcp in mcpState" :key="mcp.id" class="resource-card" :data-testid="`mcp-card-${mcp.id}`">
        <div class="resource-card__top"><span class="resource-icon" aria-hidden="true">⌘</span><span class="scope-badge" :class="{ 'is-off': !isGlobalAvailable(mcp), 'is-pending': mcp.status === 'PENDING' }">{{ isGlobalAvailable(mcp) ? t('mk.mcpGlobalAvailable') : statusLabel(mcp.status) }}</span></div>
        <h3>{{ mcp.name }}</h3><p>{{ mcp.description }}</p>
        <dl class="mcp-meta"><div><dt>{{ t('mk.mcpTransport') }}</dt><dd>{{ transportLabel(mcp) }}</dd></div><div><dt>{{ t('mk.mcpVersion') }}</dt><dd>v{{ mcp.currentVersion }}</dd></div><div><dt>{{ t('mk.mcpScope') }}</dt><dd>{{ t('mk.mcpScopePlatform') }}</dd></div></dl>
        <p v-if="mcp.reviewComment" class="review-comment">{{ mcp.reviewComment }}</p>
        <div class="resource-actions">
          <template v-if="mcp.status === 'PENDING'"><ElButton type="primary" :disabled="Boolean(mcpPendingActions[mcp.id])" :loading="Boolean(mcpPendingActions[mcp.id])" :data-testid="`mcp-approve-${mcp.id}`" @click="openReview(mcp, 'APPROVE')">{{ t('mk.mcpReviewApprove') }}</ElButton><ElButton plain :disabled="Boolean(mcpPendingActions[mcp.id])" :data-testid="`mcp-reject-${mcp.id}`" @click="openReview(mcp, 'REJECT')">{{ t('mk.mcpReviewReject') }}</ElButton></template>
          <template v-else-if="mcp.status === 'APPROVED' || mcp.status === 'DISABLED'"><ElButton type="primary" plain :loading="Boolean(mcpPendingActions[mcp.id])" :disabled="Boolean(mcpPendingActions[mcp.id])" :data-testid="`mcp-toggle-${mcp.id}`" @click="toggleEnabled(mcp)">{{ mcp.enabled ? t('mk.mcpDisable') : t('mk.mcpEnable') }}</ElButton><ElButton v-if="!mcp.enabled" text type="danger" :disabled="Boolean(mcpPendingActions[mcp.id])" :data-testid="`mcp-delete-${mcp.id}`" @click="remove(mcp)">{{ t('mk.mcpDelete') }}</ElButton></template>
          <ElButton v-else text type="danger" :disabled="Boolean(mcpPendingActions[mcp.id])" :data-testid="`mcp-delete-${mcp.id}`" @click="remove(mcp)">{{ t('mk.mcpDelete') }}</ElButton>
        </div>
      </article>
    </div>

    <ElDrawer v-model="uploadOpen" class="mcp-drawer" :teleported="false" destroy-on-close :title="t('mk.mcpUploadTitle')" size="min(100%, 36rem)" :close-on-click-modal="false" :close-on-press-escape="!mcpUploadPending" :show-close="!mcpUploadPending" :before-close="closeUpload" data-testid="mcp-upload-dialog">
      <ElForm id="mcp-upload-form" data-testid="mcp-upload-form" label-position="top" @submit.prevent="submitUpload">
        <p class="dialog-description">{{ t('mk.mcpUploadHint') }}</p>
        <div class="upload-field">
          <span class="upload-label">{{ t('mk.mcpChooseFile') }} <em aria-hidden="true">*</em></span>
          <ElUpload ref="uploadRef" data-testid="mcp-upload-upload" drag :auto-upload="false" :limit="1" accept=".json,.yaml,.yml,application/json,text/yaml" :show-file-list="false" :disabled="mcpUploadPending" :on-change="handleFileChange" :on-exceed="handleFileExceed">
            <ElIcon class="upload-icon"><UploadFilled /></ElIcon>
            <div class="upload-copy">{{ t('mk.mcpDropPrefix') }} <em>{{ t('mk.uploadDropClick') }}</em></div>
            <div class="upload-hint">{{ t('mk.mcpFileTip') }}</div>
          </ElUpload>
        </div>
        <section class="example-section" data-testid="mcp-example-section">
          <div class="example-section__heading"><span class="upload-label">{{ t('mk.mcpExamplesLabel') }}</span><span class="example-tip">{{ t('mk.mcpExamplesTip') }}</span></div>
          <div class="example-tabs" role="tablist" :aria-label="t('mk.mcpExamplesLabel')">
            <button v-for="item in examplePresets" :key="item.id" type="button" role="tab" :aria-selected="activeExample.id === item.id" :class="{ 'is-active': activeExample.id === item.id }" :data-testid="`mcp-example-tab-${item.id}`" @click="activeExampleId = item.id">{{ item.tab }}</button>
          </div>
          <div v-if="activeExample" class="example-panel" data-testid="mcp-example-panel">
            <div class="example-panel__bar">
              <span class="example-format">{{ activeExample.format }}</span>
              <span class="example-filename">{{ activeExample.filename }}</span>
              <div class="example-panel__actions">
                <ElButton size="small" :disabled="mcpUploadPending" data-testid="mcp-example-copy" @click="copyExample">{{ t('mk.mcpExampleCopy') }}</ElButton>
                <ElButton size="small" type="primary" plain :disabled="mcpUploadPending" data-testid="mcp-example-use" @click="useExample">{{ t('mk.mcpExampleUse') }}</ElButton>
              </div>
            </div>
            <p class="example-note">{{ activeExample.note }}</p>
            <pre class="example-code" data-testid="mcp-example-code"><code>{{ activeExample.content }}</code></pre>
          </div>
        </section>
        <div v-if="selectedFile" class="file-summary" data-testid="mcp-upload-file-summary">
          <span class="file-summary__meta"><strong>{{ selectedFile.name }}</strong><small>{{ formatFileSize(selectedFile.size) }}</small></span>
          <ElButton text :disabled="mcpUploadPending" :aria-label="t('mk.removeFileAria')" @click="removeSelectedFile">{{ t('mk.remove') }}</ElButton>
        </div>
        <p v-if="uploadError" class="form-error" role="alert" data-testid="mcp-upload-error">{{ uploadError }}</p>
      </ElForm>
      <template #footer>
        <div class="drawer-actions"><ElButton :disabled="mcpUploadPending" @click="closeUpload">{{ t('common.cancel') }}</ElButton><ElButton type="primary" native-type="submit" form="mcp-upload-form" :loading="mcpUploadPending" :disabled="mcpUploadPending || !selectedFile" data-testid="mcp-upload-submit">{{ mcpUploadPending ? t('mk.mcpUploading') : t('mk.mcpSubmit') }}</ElButton></div>
      </template>
    </ElDrawer>
    <ElDrawer :model-value="Boolean(reviewTarget)" class="mcp-drawer" :teleported="false" destroy-on-close :title="reviewDecision === 'APPROVE' ? t('mk.mcpReviewApproveTitle') : t('mk.mcpReviewRejectTitle')" size="min(100%, 28rem)" :close-on-click-modal="false" :close-on-press-escape="!isReviewSubmitting" :show-close="!isReviewSubmitting" :before-close="closeReview" data-testid="mcp-review-dialog" @update:model-value="(open) => { if (!open) closeReview() }">
      <ElForm id="mcp-review-form" label-position="top" @submit.prevent="submitReview">
        <p class="dialog-description">{{ reviewDecision === 'APPROVE' ? t('mk.mcpReviewApproveDesc') : t('mk.mcpReviewRejectDesc') }}</p>
        <ElInput v-model="reviewComment" type="textarea" :rows="4" :placeholder="t('mk.mcpReviewCommentPlaceholder')" :disabled="isReviewSubmitting" data-testid="mcp-review-comment" />
        <p v-if="reviewError" class="form-error" role="alert">{{ reviewError }}</p>
      </ElForm>
      <template #footer>
        <div class="drawer-actions"><ElButton :disabled="isReviewSubmitting" @click="closeReview">{{ t('common.cancel') }}</ElButton><ElButton type="primary" native-type="submit" form="mcp-review-form" :loading="isReviewSubmitting" :disabled="isReviewSubmitting" data-testid="mcp-review-submit">{{ t('common.confirm') }}</ElButton></div>
      </template>
    </ElDrawer>
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.resource-view__heading-actions { display: flex; align-items: center; gap: 0.75rem; }
.resource-kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.resource-view h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -0.04em; }
.resource-view__heading p { margin: 0.45rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; }
.resource-view__policy { color: var(--color-text-muted); font-size: 0.7rem; }
.status-tabs { display: flex; gap: 0.35rem; overflow-x: auto; padding-bottom: 0.1rem; }
.status-tabs button { border: 0; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-secondary); cursor: pointer; padding: 0.48rem 0.75rem; font-size: 0.72rem; font-weight: 700; white-space: nowrap; }
.status-tabs button.is-active { background: var(--color-accent-soft); color: var(--color-accent); }
.resource-error { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.85rem 1rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-md); color: var(--color-danger); font-size: 0.76rem; }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(15rem, 18rem)); gap: 0.75rem; }
.resource-card { display: grid; min-width: 0; padding: 1.1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); transition: border-color 160ms ease, box-shadow 160ms ease, transform 160ms ease; }
.resource-card:hover { border-color: var(--color-accent-line); box-shadow: var(--shadow-panel); transform: translateY(-2px); }
.resource-card__top { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
.resource-icon { display: grid; place-items: center; width: 1.8rem; height: 1.8rem; border-radius: var(--radius-sm); background: var(--color-cool-soft); color: var(--color-cool); }
.scope-badge { padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.62rem; }
.scope-badge.is-off { background: var(--color-fill); color: var(--color-text-muted); }
.scope-badge.is-pending { background: var(--color-warn-soft, #fff5dd); color: var(--color-warn, #a56a00); }
.resource-card h3 { margin: 1.25rem 0 0; color: var(--color-text-primary); font-size: 1rem; }
.resource-card p { min-height: 3.2rem; margin: 0.5rem 0 0.8rem; color: var(--color-text-secondary); font-size: 0.76rem; line-height: 1.6; }
.mcp-meta { display: grid; gap: 0.45rem; margin: 0.4rem 0 0; }
.mcp-meta div { display: flex; justify-content: space-between; gap: 0.5rem; }
.mcp-meta dt { color: var(--color-text-muted); font-size: 0.65rem; }
.mcp-meta dd { overflow: hidden; margin: 0; color: var(--color-text-secondary); font-size: 0.64rem; text-overflow: ellipsis; white-space: nowrap; }
.review-comment { min-height: 0 !important; margin: 0.7rem 0 0 !important; padding: 0.55rem 0.65rem; border-radius: var(--radius-sm); background: var(--color-fill); font-size: 0.68rem !important; }
.resource-actions { display: flex; flex-wrap: wrap; gap: 0.45rem; margin-top: 1.1rem; padding-top: 0.85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button) { min-height: 2.2rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.drawer-actions { display: flex; justify-content: flex-end; gap: 0.5rem; }
.dialog-description { margin: 0 0 1rem; color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }
.upload-field { display: grid; gap: 0.5rem; }
.upload-label { color: var(--color-text-secondary); font-size: 0.78rem; font-weight: 600; }
.upload-label em { color: var(--color-danger); font-style: normal; }
.upload-field :deep(.el-upload), .upload-field :deep(.el-upload-dragger) { width: 100%; }
.upload-field :deep(.el-upload-dragger) { padding: 1.35rem 1rem; border-color: var(--color-border-strong); background: var(--color-surface); }
.upload-field :deep(.el-upload-dragger:hover) { border-color: var(--color-accent); background: var(--color-accent-soft); }
.upload-icon { margin-bottom: 0.4rem; color: var(--color-accent); font-size: 1.75rem; }
.upload-copy { color: var(--color-text-primary); font-size: 0.8rem; }
.upload-copy em { color: var(--color-accent); font-style: normal; font-weight: 700; }
.upload-hint { margin-top: 0.35rem; color: var(--color-text-muted); font-size: 0.7rem; }
.example-section { display: grid; gap: 0.5rem; margin-top: 1.1rem; padding-top: 0.95rem; border-top: 1px solid var(--color-border); }
.example-section__heading { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 0.35rem 0.75rem; }
.example-tip { color: var(--color-text-muted); font-size: 0.68rem; }
.example-tabs { display: flex; flex-wrap: wrap; gap: 0.35rem; }
.example-tabs button { padding: 0.38rem 0.6rem; border: 1px solid var(--color-border); border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-secondary); cursor: pointer; font-size: 0.68rem; font-weight: 700; transition: background 160ms ease, color 160ms ease, border-color 160ms ease; }
.example-tabs button.is-active { border-color: var(--color-accent-line); background: var(--color-accent-soft); color: var(--color-accent); }
.example-panel { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.example-panel__bar { display: flex; flex-wrap: wrap; align-items: center; gap: 0.45rem; padding: 0.5rem 0.65rem; border-bottom: 1px solid var(--color-border); background: var(--color-fill); }
.example-format { padding: 0.12rem 0.38rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.62rem; font-weight: 800; }
.example-filename { overflow: hidden; color: var(--color-text-muted); font-family: var(--font-mono, monospace); font-size: 0.68rem; text-overflow: ellipsis; white-space: nowrap; }
.example-panel__actions { display: flex; gap: 0.3rem; margin-left: auto; }
.example-note { margin: 0; padding: 0.55rem 0.65rem 0; color: var(--color-text-secondary); font-size: 0.7rem; line-height: 1.55; }
.example-code { overflow: auto; max-height: 15rem; margin: 0; padding: 0.6rem 0.65rem 0.7rem; color: var(--color-text-primary); font-family: var(--font-mono, monospace); font-size: 0.7rem; line-height: 1.55; white-space: pre; }
.file-summary { display: flex; align-items: center; justify-content: space-between; gap: 1rem; margin-top: 0.75rem; padding: 0.65rem 0.75rem; border-radius: var(--radius-sm); background: var(--color-fill); color: var(--color-text-secondary); font-size: 0.72rem; }
.file-summary__meta { display: grid; min-width: 0; gap: 0.2rem; }
.file-summary__meta small { color: var(--color-text-muted); font-size: 0.68rem; }
.file-summary strong { overflow: hidden; color: var(--color-text-primary); text-overflow: ellipsis; white-space: nowrap; }
.form-error { margin: 0.65rem 0 0; color: var(--color-danger); font-size: 0.72rem; }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .resource-view__heading-actions { justify-content: space-between; } .resource-grid { grid-template-columns: 1fr; } }
</style>

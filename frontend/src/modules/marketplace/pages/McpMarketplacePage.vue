<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDialog, ElInput, ElMessage, ElMessageBox } from 'element-plus'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { notifyError } from '@/utils/notify'
import { useI18n } from '@/i18n'
import { useMarketplaceStore } from '../stores/marketplace.store'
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
const reviewTarget = computed(() => reviewTargetId.value ? store.findMcp(reviewTargetId.value) : undefined)
const isReviewSubmitting = computed(() => reviewTarget.value ? Boolean(mcpPendingActions.value[reviewTarget.value.id]) : false)

onMounted(() => { void loadCurrentStatus() })

function statusLabel(status: McpReviewStatus): string { return t(`mk.mcp${status.charAt(0)}${status.slice(1).toLowerCase()}`) }
function transportLabel(resource: McpResource): string { return resource.transport === 'STDIO' ? t('mk.mcpTransportStdio') : t('mk.mcpTransportHttp') }
function isGlobalAvailable(resource: McpResource): boolean { return resource.status === 'APPROVED' && resource.enabled }
async function loadCurrentStatus(): Promise<void> { await store.loadMcps(activeStatus.value === 'ALL' ? {} : { status: activeStatus.value }) }
async function selectStatus(status: StatusFilter): Promise<void> { if (activeStatus.value === status) return; activeStatus.value = status; await loadCurrentStatus() }

function openUpload(): void { uploadError.value = ''; selectedFile.value = null; uploadOpen.value = true }
function closeUpload(): void { if (mcpUploadPending.value) return; uploadOpen.value = false; selectedFile.value = null; uploadError.value = '' }
function handleFileChange(event: Event): void {
  const file = (event.target as HTMLInputElement).files?.[0] ?? null
  const extension = file?.name.toLowerCase().split('.').pop()
  if (file && !['json', 'yaml', 'yml'].includes(extension ?? '')) { selectedFile.value = null; uploadError.value = t('mk.mcpFileTypeInvalid'); return }
  if (file && file.size > MAX_MCP_FILE_BYTES) { selectedFile.value = null; uploadError.value = t('mk.mcpFileTooLarge'); return }
  selectedFile.value = file
  uploadError.value = ''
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

    <ElDialog v-model="uploadOpen" :teleported="false" :title="t('mk.mcpUploadTitle')" width="min(92vw, 32rem)" :close-on-click-modal="false" :close-on-press-escape="!mcpUploadPending" :show-close="!mcpUploadPending" :before-close="closeUpload" data-testid="mcp-upload-dialog">
      <form data-testid="mcp-upload-form" @submit.prevent="submitUpload"><p class="dialog-description">{{ t('mk.mcpUploadHint') }}</p><label class="file-picker"><span>{{ t('mk.mcpChooseFile') }}</span><input data-testid="mcp-upload-input" type="file" accept=".json,.yaml,.yml,application/json,text/yaml" :disabled="mcpUploadPending" @change="handleFileChange"></label><div v-if="selectedFile" class="file-summary" data-testid="mcp-upload-file-summary"><strong>{{ selectedFile.name }}</strong><span>{{ Math.max(1, Math.round(selectedFile.size / 1024)) }} KB</span></div><p v-if="uploadError" class="form-error" role="alert" data-testid="mcp-upload-error">{{ uploadError }}</p><div class="dialog-actions"><ElButton :disabled="mcpUploadPending" @click="closeUpload">{{ t('common.cancel') }}</ElButton><ElButton type="primary" native-type="submit" :loading="mcpUploadPending" :disabled="mcpUploadPending || !selectedFile" data-testid="mcp-upload-submit">{{ mcpUploadPending ? t('mk.mcpUploading') : t('mk.mcpSubmit') }}</ElButton></div></form>
    </ElDialog>
    <ElDialog :model-value="Boolean(reviewTarget)" :teleported="false" :title="reviewDecision === 'APPROVE' ? t('mk.mcpReviewApproveTitle') : t('mk.mcpReviewRejectTitle')" width="min(92vw, 32rem)" :close-on-click-modal="false" :show-close="!isReviewSubmitting" :before-close="closeReview" data-testid="mcp-review-dialog" @update:model-value="(open) => { if (!open) closeReview() }">
      <form @submit.prevent="submitReview"><p class="dialog-description">{{ reviewDecision === 'APPROVE' ? t('mk.mcpReviewApproveDesc') : t('mk.mcpReviewRejectDesc') }}</p><ElInput v-model="reviewComment" type="textarea" :rows="4" :placeholder="t('mk.mcpReviewCommentPlaceholder')" :disabled="isReviewSubmitting" data-testid="mcp-review-comment" /><p v-if="reviewError" class="form-error" role="alert">{{ reviewError }}</p><div class="dialog-actions"><ElButton :disabled="isReviewSubmitting" @click="closeReview">{{ t('common.cancel') }}</ElButton><ElButton type="primary" native-type="submit" :loading="isReviewSubmitting" :disabled="isReviewSubmitting" data-testid="mcp-review-submit">{{ t('common.confirm') }}</ElButton></div></form>
    </ElDialog>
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
.resource-actions, .dialog-actions { display: flex; flex-wrap: wrap; gap: 0.45rem; margin-top: 1.1rem; padding-top: 0.85rem; border-top: 1px solid var(--color-border); }
.resource-actions :deep(.el-button), .dialog-actions :deep(.el-button) { min-height: 2.2rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.dialog-actions { justify-content: flex-end; margin-top: 1rem; padding-top: 1rem; }
.dialog-description { margin: 0 0 1rem; color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }
.file-picker { display: grid; gap: 0.5rem; padding: 1rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-md); color: var(--color-text-secondary); cursor: pointer; font-size: 0.76rem; }
.file-picker input { width: 100%; font-size: 0.72rem; }
.file-summary { display: flex; justify-content: space-between; gap: 1rem; margin-top: 0.75rem; padding: 0.65rem 0.75rem; border-radius: var(--radius-sm); background: var(--color-fill); color: var(--color-text-secondary); font-size: 0.72rem; }
.file-summary strong { overflow: hidden; color: var(--color-text-primary); text-overflow: ellipsis; white-space: nowrap; }
.form-error { margin: 0.65rem 0 0; color: var(--color-danger); font-size: 0.72rem; }
@media (max-width: 40rem) { .resource-view__heading { align-items: stretch; flex-direction: column; } .resource-view__heading-actions { justify-content: space-between; } .resource-grid { grid-template-columns: 1fr; } }
</style>

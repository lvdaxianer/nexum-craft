<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { ElButton, ElDrawer, ElEmpty, ElForm, ElFormItem, ElInput, ElMessage, ElMessageBox, ElTabPane, ElTabs } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import PromptEditDrawer from '../components/PromptEditDrawer.vue'
import PromptResourceCard from '../components/PromptResourceCard.vue'
import PromptVersionHistoryDrawer from '../components/PromptVersionHistoryDrawer.vue'
import { usePromptStore } from '../stores/prompt.store'
import type { PromptFormInput, PromptReviewStatus } from '../prompt.types'
import { notifyError } from '@/utils/notify'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const store = usePromptStore()
const activeTab = shallowRef<'ALL' | PromptReviewStatus>('ALL')
const drawerOpen = shallowRef(false)
const drawerMode = shallowRef<'create' | 'edit'>('create')
const editId = shallowRef<string | null>(null)
const submitting = shallowRef(false)
const submitError = shallowRef('')
const reviewOpen = shallowRef(false)
const reviewId = shallowRef<string | null>(null)
const reviewComment = shallowRef('')
const reviewSubmitting = shallowRef(false)
const reviewError = shallowRef('')
const versionDrawerOpen = shallowRef(false)
const versionPromptId = shallowRef<string | null>(null)
const visiblePrompts = computed(() => activeTab.value === 'ALL' ? store.state.items : store.state.items.filter((prompt) => prompt.reviewStatus === activeTab.value))

onMounted(() => { void store.loadPrompts() })

function openCreate(): void { drawerMode.value = 'create'; editId.value = null; submitError.value = ''; drawerOpen.value = true }
function openEdit(id: string): void { drawerMode.value = 'edit'; editId.value = id; submitError.value = ''; drawerOpen.value = true }
function closeDrawer(): void { if (!submitting.value) drawerOpen.value = false }
function openVersionHistory(id: string): void { versionPromptId.value = id; versionDrawerOpen.value = true }
function closeVersionHistory(): void { versionDrawerOpen.value = false; versionPromptId.value = null }

async function submitPrompt(input: PromptFormInput): Promise<void> {
  submitting.value = true; submitError.value = ''
  try {
    if (drawerMode.value === 'create') await store.createPrompt(input)
    else if (editId.value) await store.updatePrompt(editId.value, input)
    drawerOpen.value = false
    ElMessage.success(drawerMode.value === 'create' ? t('mk.promptCreated') : t('mk.promptSaved'))
  } catch (error) { submitError.value = error instanceof Error ? error.message : t('mk.promptSaveFailed') } finally { submitting.value = false }
}

function openReject(id: string): void {
  reviewId.value = id
  reviewComment.value = ''
  reviewError.value = ''
  reviewOpen.value = true
}

function closeReview(force = false): void {
  if (reviewSubmitting.value && !force) return
  reviewOpen.value = false
  reviewId.value = null
  reviewComment.value = ''
  reviewError.value = ''
}

function handleReviewClose(): void {
  closeReview()
}

async function submitReview(id: string, decision: 'APPROVE' | 'REJECT', comment?: string): Promise<void> {
  const prompt = store.findPrompt(id); if (!prompt) return
  try {
    await store.reviewPrompt(id, { decision, lockVersion: prompt.lockVersion, comment })
    if (decision === 'REJECT') closeReview(true)
    ElMessage.success(decision === 'APPROVE' ? t('mk.promptApprovedToast') : t('mk.promptRejectedToast'))
  } catch (error) {
    if (decision === 'REJECT') reviewError.value = error instanceof Error ? error.message : t('mk.promptReviewFailed')
    else notifyError(error instanceof Error ? error.message : t('mk.promptReviewFailed'))
  }
}

async function review(id: string, decision: 'APPROVE' | 'REJECT'): Promise<void> {
  if (decision === 'REJECT') {
    openReject(id)
    return
  }
  await submitReview(id, decision)
}

async function confirmReject(): Promise<void> {
  if (!reviewId.value) return
  reviewSubmitting.value = true
  reviewError.value = ''
  try {
    await submitReview(reviewId.value, 'REJECT', reviewComment.value.trim() || undefined)
  } finally {
    reviewSubmitting.value = false
  }
}
async function toggleEnabled(id: string): Promise<void> { const prompt = store.findPrompt(id); if (!prompt) return; const enabled = !prompt.enabled; try { await store.setPromptEnabled(id, { published: enabled, lockVersion: prompt.lockVersion }); ElMessage.success(enabled ? t('mk.promptEnabledToast') : t('mk.promptDisabledToast')) } catch (error) { notifyError(error instanceof Error ? error.message : t('mk.promptToggleFailed')) } }
async function togglePublication(id: string): Promise<void> { const prompt = store.findPrompt(id); if (!prompt) return; const published = prompt.publicationStatus !== 'PUBLIC'; try { await store.setPromptPublication(id, { published, lockVersion: prompt.lockVersion }); ElMessage.success(published ? t('mk.promptPublishedToast') : t('mk.promptUnpublishedToast')) } catch (error) { notifyError(error instanceof Error ? error.message : t('mk.promptPublicationFailed')) } }
async function deletePrompt(id: string): Promise<void> {
  const prompt = store.findPrompt(id)
  if (!prompt) return
  try {
    await ElMessageBox.confirm(t('mk.deletePromptConfirm', { name: prompt.name }), t('mk.deletePromptTitle'), { type: 'warning', confirmButtonText: t('pj.confirmDelete'), cancelButtonText: t('common.cancel') })
    await store.removePrompt(id)
    ElMessage.success(t('mk.promptDeletedToast'))
  } catch (error) {
    if (error === 'cancel' || error === 'close') return
    notifyError(error instanceof Error ? error.message : t('mk.promptDeleteFailed'))
  }
}
</script>

<template>
  <section class="resource-view">
    <div class="resource-view__heading">
      <div><span class="resource-kicker">PROMPT MARKETPLACE</span><h2>{{ t('mk.promptTitle') }}</h2><p>{{ t('mk.promptDesc') }}</p></div>
      <div class="resource-view__actions">
        <ElButton data-testid="prompt-refresh-button" :disabled="store.state.loading" @click="store.loadPrompts()">
          {{ store.state.loading ? t('common.refreshing') : t('common.refresh') }}<span v-if="store.state.loading" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
        </ElButton>
        <ElButton type="primary" data-testid="prompt-create-button" @click="openCreate">{{ t('mk.createPrompt') }}</ElButton>
      </div>
    </div>
    <ElTabs v-model="activeTab" class="prompt-tabs">
      <ElTabPane :label="t('session.all')" name="ALL" />
      <ElTabPane :label="t('mk.reviewPending')" name="PENDING" />
      <ElTabPane :label="t('mk.reviewApproved')" name="APPROVED" />
      <ElTabPane :label="t('mk.reviewRejected')" name="REJECTED" />
    </ElTabs>
    <div class="resource-view__list" :aria-busy="store.state.loading">
      <p v-if="store.state.error" class="state-error" role="alert">{{ store.state.error }} <ElButton text @click="store.loadPrompts()">{{ t('common.retry') }}</ElButton></p>
      <ListSkeleton v-else-if="store.state.loading && store.state.items.length === 0" variant="card" />
      <template v-else>
        <div v-if="store.state.loading" class="list-refreshing" role="status" data-testid="prompt-list-refreshing">
          {{ t('mk.promptUpdating') }}<span class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
        </div>
        <ElEmpty v-if="visiblePrompts.length === 0" :description="t('mk.promptEmpty')" />
        <div v-else class="resource-grid"><PromptResourceCard v-for="prompt in visiblePrompts" :key="prompt.id" :prompt-id="prompt.id" :pending="Boolean(store.pendingActions[prompt.id])" @edit="openEdit" @version-history="openVersionHistory" @review="review" @toggle-enabled="toggleEnabled" @toggle-publication="togglePublication" @delete="deletePrompt" /></div>
      </template>
    </div>
    <PromptEditDrawer :open="drawerOpen" :mode="drawerMode" :prompt-id="editId" :submitting="submitting" :error="submitError" @close="closeDrawer" @submit="submitPrompt" />
    <PromptVersionHistoryDrawer :open="versionDrawerOpen" :prompt-id="versionPromptId" @close="closeVersionHistory" />
    <ElDrawer
      v-if="reviewOpen"
      data-testid="prompt-review-dialog"
      :title="t('mk.rejectPromptTitle')"
      :model-value="reviewOpen"
      :close-on-press-escape="!reviewSubmitting"
      :close-on-click-modal="!reviewSubmitting"
      :show-close="!reviewSubmitting"
      size="min(100%, 36rem)"
      @close="handleReviewClose"
    >
      <ElForm id="prompt-reject-form" @submit.prevent="confirmReject">
        <ElFormItem :label="t('mk.rejectReasonLabel')">
          <ElInput v-model="reviewComment" data-testid="prompt-review-comment" type="textarea" :rows="4" :disabled="reviewSubmitting" :placeholder="t('mk.rejectReasonPlaceholder')" />
        </ElFormItem>
        <p v-if="reviewError" class="state-error" role="alert">{{ reviewError }}</p>
      </ElForm>
      <template #footer>
        <div class="review-actions">
          <ElButton :disabled="reviewSubmitting" @click="handleReviewClose">{{ t('common.cancel') }}</ElButton>
          <ElButton data-testid="prompt-review-submit-button" type="danger" native-type="button" :loading="reviewSubmitting" :disabled="reviewSubmitting" @click="confirmReject">{{ t('mk.confirmReject') }}</ElButton>
        </div>
      </template>
    </ElDrawer>
  </section>
</template>

<style lang="scss" scoped>
.resource-view { display: grid; gap: 1rem; }
.resource-view__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; }
.resource-view__actions { display: flex; align-items: center; gap: .5rem; flex-shrink: 0; }
.resource-view__list { display: grid; gap: .65rem; }
.list-refreshing { display: flex; align-items: center; padding: .35rem .1rem; color: var(--color-text-secondary); font-size: .74rem; }
.resource-kicker { color: var(--color-accent); font-size: .65rem; font-weight: 800; letter-spacing: .12em; }
.resource-view__heading h2 { margin: .45rem 0; color: var(--color-text-primary); }
.resource-view__heading p { margin: 0; color: var(--color-text-secondary); font-size: .8rem; }
.resource-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(17rem, 1fr)); gap: 1rem; }
.state-error { margin: 0; color: var(--color-danger); font-size: .78rem; }
.review-actions { display: flex; justify-content: flex-end; gap: .5rem; }
</style>

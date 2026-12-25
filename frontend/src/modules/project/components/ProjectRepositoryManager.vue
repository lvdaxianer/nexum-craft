<script setup lang="ts">
import { computed, reactive, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElInput } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import { useI18n } from '@/i18n'
import { saveSourcePreparation, type SourcePreparationRepository } from '@/modules/session/source-preparation'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import {
  deriveRepositoryDirectory,
  isProjectRepositoryDraftValid,
  toProjectRepositoryInputs,
  type ProjectRepositoryDraft,
} from '../repository-config'
import { useProjectStore, type ProjectRecord } from '../stores/project.store'
import type { ProjectRepositoryRecord } from '../api'

const NEW_DRAFT_ID = '__new-repository__'
const EDITOR_DRAWER_Z_INDEX = 42

interface Props {
  projectId: string
  disabled?: boolean
}

const props = withDefaults(defineProps<Props>(), { disabled: false })
const { t } = useI18n()
const router = useRouter()
const projectStore = useProjectStore()
const workspaceStore = useWorkspaceStore()

const drafts = reactive<ProjectRepositoryDraft[]>([])
const editingId = shallowRef<string | null>(null)
const editForm = reactive({ source: '', branch: 'main', purpose: '' })
const removingId = shallowRef<string | null>(null)
const removeReference = shallowRef<HTMLElement | null>(null)
const removeError = shallowRef('')
const submitting = shallowRef(false)
const errorMessage = shallowRef('')
const syncRepositories = shallowRef<SourcePreparationRepository[]>([])

const project = computed(() => projectStore.getProjectById(props.projectId))
const workspaces = computed(() => workspaceStore.getWorkspacesByProject(props.projectId).filter((workspace) => !workspace.archived))
const repositoryRecords = computed(() => project.value?.repositories ?? [])
const isCreating = computed(() => editingId.value === NEW_DRAFT_ID)
const removingTarget = computed(() => drafts.find((item) => item.id === removingId.value))
const editTargetDirectory = computed(() => deriveRepositoryDirectory(editForm.source))
const formDisabled = computed(() => props.disabled || Boolean(editingId.value) || submitting.value)

function repositoryDraftsFromProject(record: ProjectRecord | undefined): ProjectRepositoryDraft[] {
  const records = Array.isArray(record?.repositories)
    ? record.repositories
    : record?.type === 'git' && record.source
      ? [{ source: record.source, branch: 'main', purpose: '' }]
      : []
  return records.map((repository, index) => ({
    id: `repository-${index}-${repository.source}`,
    source: repository.source,
    branch: repository.branch || 'main',
    purpose: repository.purpose ?? '',
  }))
}

function syncDraftsFromProject(): void {
  drafts.splice(0, drafts.length, ...repositoryDraftsFromProject(project.value))
}

watch(project, () => {
  if (!editingId.value && !submitting.value) syncDraftsFromProject()
}, { immediate: true })

function recordFor(draft: ProjectRepositoryDraft): ProjectRepositoryRecord | undefined {
  return repositoryRecords.value.find((record) => record.source === draft.source)
}

function statusLabel(draft: ProjectRepositoryDraft): string {
  const status = recordFor(draft)?.status
  if (status === 'READY') return t('pj.repoReady')
  if (status === 'FAILED') return t('pj.repoFailed')
  if (status === 'PROCESSING') return t('pj.repoProcessing')
  return t('pj.repoPending')
}

function statusClass(draft: ProjectRepositoryDraft): string {
  return `is-${recordFor(draft)?.status?.toLowerCase() || 'pending'}`
}

function beginEdit(id: string): void {
  if (formDisabled.value) return
  const target = drafts.find((item) => item.id === id)
  if (!target) return
  Object.assign(editForm, { source: target.source, branch: target.branch, purpose: target.purpose })
  errorMessage.value = ''
  removingId.value = null
  editingId.value = id
}

function addRepository(): void {
  if (formDisabled.value) return
  Object.assign(editForm, { source: '', branch: 'main', purpose: '' })
  errorMessage.value = ''
  removingId.value = null
  editingId.value = NEW_DRAFT_ID
}

function requestRemove(draft: ProjectRepositoryDraft, event: MouseEvent): void {
  if (formDisabled.value) return
  errorMessage.value = ''
  removeError.value = ''
  removingId.value = draft.id
  removeReference.value = event.currentTarget as HTMLElement
}

function closeRemove(): void {
  if (submitting.value) return
  removingId.value = null
  removeReference.value = null
  removeError.value = ''
}

function cancelEdit(): void {
  if (submitting.value) return
  editingId.value = null
  errorMessage.value = ''
}

function validateEditDraft(): boolean {
  const candidate: ProjectRepositoryDraft = {
    id: editingId.value || '',
    source: editForm.source,
    branch: editForm.branch || 'main',
    purpose: editForm.purpose,
  }
  if (!isProjectRepositoryDraftValid(candidate)) {
    errorMessage.value = t('pj.repoInvalid')
    return false
  }
  const directory = deriveRepositoryDirectory(editForm.source)
  const duplicated = drafts.some((item) => item.id !== editingId.value && deriveRepositoryDirectory(item.source) === directory)
  if (duplicated) {
    errorMessage.value = t('pj.repoDuplicate')
    return false
  }
  return true
}

async function persistInputs(inputs: ReturnType<typeof toProjectRepositoryInputs>): Promise<void> {
  if (!project.value || submitting.value) return
  const previousDirectories = new Set(
    repositoryDraftsFromProject(project.value).map((item) => deriveRepositoryDirectory(item.source)),
  )
  submitting.value = true
  errorMessage.value = ''
  try {
    await projectStore.updateProjectRepositories(props.projectId, inputs)
    syncRepositories.value = inputs
      .filter((repository) => !previousDirectories.has(deriveRepositoryDirectory(repository.source)))
      .map((repository) => ({
        source: repository.source,
        branch: repository.branch || 'main',
        directoryName: deriveRepositoryDirectory(repository.source),
        purpose: repository.purpose,
        status: 'PENDING',
        retryable: true,
      }))
    return
  } finally {
    submitting.value = false
  }
}

async function saveRepositories(): Promise<void> {
  if (props.disabled || submitting.value || !editingId.value || !validateEditDraft()) return
  const normalizedBranch = editForm.branch.trim() || 'main'
  const nextDrafts: ProjectRepositoryDraft[] = isCreating.value
    ? [...drafts, { id: NEW_DRAFT_ID, source: editForm.source, branch: normalizedBranch, purpose: editForm.purpose }]
    : drafts.map((item) => item.id === editingId.value
        ? { ...item, source: editForm.source, branch: normalizedBranch, purpose: editForm.purpose }
        : item)
  try {
    await persistInputs(toProjectRepositoryInputs(nextDrafts))
    syncDraftsFromProject()
    editingId.value = null
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : t('pj.repoSaveFailed')
  }
}

async function confirmRemove(): Promise<void> {
  if (!removingTarget.value || submitting.value) return
  const remaining = drafts.filter((item) => item.id !== removingId.value)
  try {
    await persistInputs(toProjectRepositoryInputs(remaining))
    const remainingDirectories = new Set(remaining.map((item) => deriveRepositoryDirectory(item.source)))
    syncRepositories.value = syncRepositories.value.filter((item) => remainingDirectories.has(item.directoryName))
    syncDraftsFromProject()
    removingId.value = null
    removeReference.value = null
    removeError.value = ''
  } catch (error) {
    removeError.value = error instanceof Error ? error.message : t('pj.repoSaveFailed')
  }
}

function syncWorkspace(workspaceId: string): void {
  if (!syncRepositories.value.length) return
  saveSourcePreparation(workspaceId, { repositories: syncRepositories.value })
  void router.push(`/workspaces/${workspaceId}/session`)
}
</script>

<template>
  <section class="repository-manager" data-testid="repository-manager">
    <div class="repository-manager__heading">
      <div>
        <strong>{{ t('pj.repoTitle') }}</strong>
        <p>{{ t('pj.repoHint') }}</p>
      </div>
      <ElButton size="small" type="primary" plain :disabled="formDisabled" data-testid="repository-add" @click="addRepository">
        {{ t('pj.addRepo') }}
      </ElButton>
    </div>

    <p v-if="errorMessage && !editingId" class="repository-manager__error" role="alert">{{ errorMessage }}</p>

    <ul v-if="drafts.length" class="repository-manager__list">
      <li v-for="(draft, index) in drafts" :key="draft.id" class="repository-manager__row">
        <div class="repository-manager__summary">
          <div class="repository-manager__summary-title">
            <strong>{{ deriveRepositoryDirectory(draft.source) || t('pj.unnamedRepo') }}</strong>
            <em class="repo-status" :class="statusClass(draft)">{{ statusLabel(draft) }}</em>
          </div>
          <small :title="draft.source">{{ draft.source }}</small>
          <p class="repository-manager__branch">
            <span>{{ t('pj.repoBranchLabel') }} {{ draft.branch }}</span>
            <span v-if="draft.purpose">· {{ draft.purpose }}</span>
          </p>
        </div>
        <span class="repository-manager__actions">
          <ElButton
            size="small"
            text
            type="primary"
            :disabled="formDisabled"
            :data-testid="`repository-edit-${index}`"
            @click="beginEdit(draft.id)"
          >
            {{ t('pj.edit') }}
          </ElButton>
          <ElButton
            size="small"
            text
            type="danger"
            :disabled="formDisabled"
            :data-testid="`repository-remove-${index}`"
            @click="requestRemove(draft, $event)"
          >
            {{ t('common.delete') }}
          </ElButton>
        </span>
      </li>
    </ul>
    <p v-else class="repository-manager__empty">{{ t('pj.repoEmpty') }}</p>

    <div v-if="syncRepositories.length && workspaces.length" class="repository-manager__sync" data-testid="repository-sync-panel">
      <div class="repository-manager__sync-head">
        <strong>{{ t('pj.repoSyncTitle') }}</strong>
        <ElButton text size="small" :aria-label="t('common.close')" data-testid="repository-sync-dismiss" @click="syncRepositories = []">×</ElButton>
      </div>
      <p>{{ t('pj.repoSyncHint') }}</p>
      <div v-for="workspace in workspaces" :key="workspace.id" class="repository-manager__sync-row">
        <span>{{ workspace.name }}</span>
        <ElButton size="small" type="primary" :disabled="disabled || submitting" :data-testid="`repository-sync-${workspace.id}`" @click="syncWorkspace(workspace.id)">
          {{ t('pj.repoSyncAction') }}
        </ElButton>
      </div>
    </div>

    <ActionConfirmPopover
      :open="Boolean(removingTarget)"
      :reference="removeReference"
      :title="t('pj.repoDeleteTitle')"
      :description="t('pj.repoDeleteConfirm', { source: removingTarget?.source || '' })"
      :error="removeError"
      :submitting="submitting"
      danger
      @close="closeRemove"
      @confirm="confirmRemove"
    />

    <AppDrawer
      v-if="editingId"
      width="36rem"
      :z-index="EDITOR_DRAWER_Z_INDEX"
      eyebrow="GIT REPOSITORY"
      :title="isCreating ? t('pj.repoAddTitle') : t('pj.repoEditTitle')"
      data-testid="repository-editor-drawer"
      @close="cancelEdit"
    >
      <template #subheader>
        <p class="repository-editor__desc">{{ t('pj.repoEditorDesc') }}</p>
      </template>

      <form class="repository-editor" @submit.prevent="saveRepositories">
        <label class="repository-editor__field">
          <span>{{ t('pj.repoSourceLabel') }} <i aria-hidden="true">*</i></span>
          <ElInput
            v-model="editForm.source"
            size="large"
            :disabled="submitting"
            :placeholder="t('pj.repoSourcePlaceholder')"
            clearable
            data-testid="repository-source-input"
          />
          <small>{{ t('pj.repoSourceHint') }}</small>
        </label>

        <div class="repository-editor__row">
          <label class="repository-editor__field">
            <span>{{ t('pj.repoBranchLabel') }} <i aria-hidden="true">*</i></span>
            <ElInput
              v-model="editForm.branch"
              size="large"
              :disabled="submitting"
              :placeholder="t('pj.repoBranchPlaceholder')"
              data-testid="repository-branch-input"
            />
          </label>
          <label class="repository-editor__field">
            <span>{{ t('pj.repoPurposeLabel') }}</span>
            <ElInput
              v-model="editForm.purpose"
              size="large"
              :disabled="submitting"
              :placeholder="t('pj.repoPurposePlaceholder')"
              data-testid="repository-purpose-input"
            />
          </label>
        </div>

        <div class="repository-editor__target-card">
          <span>{{ t('pj.repoTarget') }}</span>
          <code>git/{{ editTargetDirectory || t('pj.unnamedRepo') }}/</code>
          <p>{{ t('pj.repoTargetDesc') }}</p>
        </div>

        <p v-if="errorMessage" class="repository-manager__error" role="alert">{{ errorMessage }}</p>

        <div class="repository-editor__actions">
          <ElButton :disabled="submitting" data-testid="repository-cancel" @click="cancelEdit">
            {{ t('common.cancel') }}
          </ElButton>
          <ElButton
            type="primary"
            :loading="submitting"
            :disabled="submitting"
            data-testid="repository-save"
            @click="saveRepositories"
          >
            {{ submitting ? t('common.saving') : t('common.save') }}
          </ElButton>
        </div>
      </form>
    </AppDrawer>
  </section>
</template>

<style scoped lang="scss">
.repository-manager {
  display: grid;
  gap: 0.75rem;
}

.repository-manager__heading,
.repository-manager__sync-head,
.repository-manager__sync-row,
.repository-manager__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.repository-manager__heading strong,
.repository-manager__sync strong {
  color: var(--color-text-primary);
  font-size: 0.82rem;
}

.repository-manager__heading p,
.repository-manager__sync p {
  margin: 0.3rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  line-height: 1.5;
}

.repository-manager__list {
  display: grid;
  gap: 0.55rem;
  margin: 0;
  padding: 0;
  list-style: none;
}

.repository-manager__row {
  align-items: flex-start;
  padding: 0.8rem 0.85rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
}

.repository-manager__row--editing {
  border-color: var(--color-accent-line);
  background: var(--color-surface-inset);
}

.repository-editor__desc {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.6;
}

.repository-editor {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 1.15rem;
}

.repository-editor__row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1.2fr);
  gap: 0.85rem;
}

.repository-editor__field {
  display: grid;
  min-width: 0;
  align-content: start;
  gap: 0.45rem;
}

.repository-editor__field > span {
  color: var(--color-text-primary);
  font-size: 0.8rem;
  font-weight: 600;
}

.repository-editor__field > span i {
  color: var(--color-danger);
  font-style: normal;
}

.repository-editor__field small {
  color: var(--color-text-muted);
  font-size: 0.74rem;
  line-height: 1.5;
}

.repository-editor__target-card {
  display: grid;
  gap: 0.4rem;
  padding: 0.9rem 1rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
}

.repository-editor__target-card > span {
  color: var(--color-text-secondary);
  font-size: 0.74rem;
}

.repository-editor__target-card code {
  color: var(--color-accent-strong);
  font-family: var(--font-mono);
  font-size: 0.92rem;
  font-weight: 700;
}

.repository-editor__target-card p {
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 0.74rem;
  line-height: 1.5;
}

.repository-editor__actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.6rem;
  margin-top: auto;
  padding-top: 1rem;
  border-top: 1px solid var(--color-border);
}

.repository-editor__actions :deep(.el-button) {
  min-width: 5.5rem;
  min-height: 2.4rem;
}

.repository-manager__summary {
  display: grid;
  min-width: 0;
  flex: 1;
  gap: 0.3rem;
}

.repository-manager__summary-title {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.55rem;
}

.repository-manager__summary strong {
  color: var(--color-text-primary);
  font-size: 0.8rem;
}

.repository-manager__summary small {
  overflow: hidden;
  color: var(--color-text-muted);
  font-family: var(--font-mono);
  font-size: 0.7rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.repository-manager__branch {
  display: flex;
  flex-wrap: wrap;
  gap: 0.4rem;
  margin: 0;
  color: var(--color-text-secondary);
  font-size: 0.72rem;
}

.repo-status {
  display: inline-flex;
  align-items: center;
  gap: 0.32rem;
  padding: 0.16rem 0.5rem;
  border-radius: var(--radius-pill);
  background: var(--color-warning-soft);
  color: var(--color-warning-ink);
  font-size: 0.68rem;
  font-style: normal;
  font-weight: 600;
}

.repo-status::before {
  width: 0.34rem;
  height: 0.34rem;
  border-radius: 50%;
  background: currentColor;
  content: '';
}

.repo-status.is-ready {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.repo-status.is-processing {
  background: var(--color-cool-soft);
  color: var(--color-cool);
}

.repo-status.is-failed {
  background: var(--color-danger-soft);
  color: var(--color-danger);
}

.repository-manager__actions {
  display: flex;
  flex: 0 0 auto;
  gap: 0.25rem;
}

.repository-manager__error {
  margin: 0;
  padding: 0.5rem 0.65rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.74rem;
}

.repository-manager__empty {
  margin: 0;
  padding: 0.85rem;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-md);
  color: var(--color-text-muted);
  font-size: 0.76rem;
  text-align: center;
}

.repository-manager__sync {
  display: grid;
  gap: 0.45rem;
  padding: 0.8rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
}

.repository-manager__sync-head :deep(.el-button) {
  margin-left: auto;
}

.repository-manager__sync-row {
  color: var(--color-text-primary);
  font-size: 0.76rem;
}

@media (max-width: 34rem) {
  .repository-editor__row {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>

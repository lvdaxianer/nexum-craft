<script setup lang="ts">
import { computed, reactive, shallowRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton, ElInput } from 'element-plus'
import { useI18n } from '@/i18n'
import { saveSourcePreparation, type SourcePreparationRepository } from '@/modules/session/source-preparation'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import { deriveRepositoryDirectory } from '../repository-config'
import { useProjectStore, type ProjectRecord } from '../stores/project.store'
import type { ProjectRepositoryInput, ProjectRepositoryRecord } from '../api'

interface Props { projectId: string; disabled?: boolean }

interface RepositoryDraft extends ProjectRepositoryInput {
  id: string
}

const props = withDefaults(defineProps<Props>(), { disabled: false })
const { t } = useI18n()
const router = useRouter()
const projectStore = useProjectStore()
const workspaceStore = useWorkspaceStore()
const drafts = reactive<RepositoryDraft[]>([])
const editingId = shallowRef<string | null>(null)
const removingId = shallowRef<string | null>(null)
const submitting = shallowRef(false)
const errorMessage = shallowRef('')
const syncRepositories = shallowRef<SourcePreparationRepository[]>([])

const project = computed(() => projectStore.getProjectById(props.projectId))
const workspaces = computed(() => workspaceStore.getWorkspacesByProject(props.projectId).filter((workspace) => !workspace.archived))
const repositoryRecords = computed(() => project.value?.repositories ?? [])

function repositoryInputFromProject(record: ProjectRecord | undefined): RepositoryDraft[] {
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

watch(project, (value) => {
  if (editingId.value === null) {
    drafts.splice(0, drafts.length, ...repositoryInputFromProject(value))
  }
}, { immediate: true })

function recordFor(draft: RepositoryDraft): ProjectRepositoryRecord | undefined {
  return repositoryRecords.value.find((record) => record.source === draft.source)
}

function statusLabel(draft: RepositoryDraft): string {
  const status = recordFor(draft)?.status
  if (status === 'READY') return t('pj.repoReady')
  if (status === 'FAILED') return t('pj.repoFailed')
  if (status === 'PROCESSING') return t('pj.repoProcessing')
  return t('pj.repoPending')
}

function beginEdit(id: string): void {
  if (props.disabled || submitting.value) return
  errorMessage.value = ''
  removingId.value = null
  editingId.value = id
}

function addRepository(): void {
  if (props.disabled || submitting.value) return
  const id = `repository-new-${Date.now()}`
  drafts.push({ id, source: '', branch: 'main', purpose: '' })
  errorMessage.value = ''
  removingId.value = null
  editingId.value = id
}

function requestRemove(id: string): void {
  if (props.disabled || submitting.value) return
  errorMessage.value = ''
  editingId.value = null
  removingId.value = removingId.value === id ? null : id
}

function cancelEdit(): void {
  if (submitting.value) return
  const current = repositoryInputFromProject(project.value)
  drafts.splice(0, drafts.length, ...current)
  editingId.value = null
  errorMessage.value = ''
}

function validateDrafts(): boolean {
  if (!drafts.length) return true
  const directories = new Set<string>()
  for (const draft of drafts) {
    const directory = deriveRepositoryDirectory(draft.source)
    if (!draft.source.trim() || !draft.branch?.trim() || !directory) {
      errorMessage.value = t('pj.repoInvalid')
      return false
    }
    if (directories.has(directory)) {
      errorMessage.value = t('pj.repoDuplicate')
      return false
    }
    directories.add(directory)
  }
  return true
}

async function saveRepositories(): Promise<void> {
  if (props.disabled || submitting.value || !project.value || !validateDrafts()) return
  submitting.value = true
  errorMessage.value = ''
  const previousDirectories = new Set(repositoryInputFromProject(project.value).map((item) => deriveRepositoryDirectory(item.source)))
  try {
    const inputs = drafts.map(({ source, branch, purpose }) => ({ source: source.trim(), branch: branch?.trim() || 'main', purpose: purpose?.trim() || undefined }))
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
    editingId.value = null
  } catch (error) {
    errorMessage.value = error instanceof Error ? error.message : t('pj.repoSaveFailed')
  } finally {
    submitting.value = false
  }
}

async function confirmRemove(): Promise<void> {
  if (!removingId.value || submitting.value) return
  const target = drafts.find((item) => item.id === removingId.value)
  if (!target) return
  drafts.splice(drafts.findIndex((item) => item.id === target.id), 1)
  removingId.value = null
  await saveRepositories()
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
      <ElButton size="small" type="primary" plain :disabled="disabled || submitting" data-testid="repository-add" @click="addRepository">{{ t('pj.addRepo') }}</ElButton>
    </div>
    <p v-if="errorMessage" class="repository-manager__error" role="alert">{{ errorMessage }}</p>
    <ul v-if="drafts.length" class="repository-manager__list">
      <li v-for="(draft, index) in drafts" :key="draft.id" class="repository-manager__row">
        <template v-if="editingId === draft.id">
          <div class="repository-manager__fields">
            <ElInput v-model="draft.source" :disabled="submitting" :placeholder="t('pj.repoSourcePlaceholder')" data-testid="repository-source-input" />
            <ElInput v-model="draft.branch" :disabled="submitting" :placeholder="t('pj.repoBranchPlaceholder')" data-testid="repository-branch-input" />
            <ElInput v-model="draft.purpose" :disabled="submitting" :placeholder="t('pj.repoPurposePlaceholder')" data-testid="repository-purpose-input" />
            <small>{{ t('pj.repoTarget') }} <code>git/{{ deriveRepositoryDirectory(draft.source) || t('pj.unnamedRepo') }}/</code></small>
          </div>
          <span class="repository-manager__actions">
            <ElButton size="small" :disabled="submitting" data-testid="repository-cancel" @click="cancelEdit">{{ t('common.cancel') }}</ElButton>
            <ElButton size="small" type="primary" :loading="submitting" :disabled="submitting" data-testid="repository-save" @click="saveRepositories">{{ submitting ? t('common.saving') : t('common.save') }}</ElButton>
          </span>
        </template>
        <template v-else>
          <div class="repository-manager__summary">
            <strong>{{ deriveRepositoryDirectory(draft.source) || t('pj.unnamedRepo') }}</strong>
            <small>{{ draft.source }} · {{ draft.branch }}<span v-if="draft.purpose"> · {{ draft.purpose }}</span></small>
            <em :class="`is-${recordFor(draft)?.status?.toLowerCase() || 'pending'}`">{{ statusLabel(draft) }}</em>
          </div>
          <span class="repository-manager__actions">
            <ElButton size="small" text type="primary" :disabled="disabled || submitting" :data-testid="`repository-edit-${index}`" @click="beginEdit(draft.id)">{{ t('pj.edit') }}</ElButton>
            <ElButton size="small" text type="danger" :disabled="disabled || submitting" :data-testid="`repository-remove-${index}`" @click="requestRemove(draft.id)">{{ t('common.delete') }}</ElButton>
          </span>
        </template>
        <div v-if="removingId === draft.id" class="repository-manager__confirm">
          <span>{{ t('pj.repoDeletePrompt') }}</span>
          <ElButton size="small" type="danger" :disabled="submitting" data-testid="repository-confirm-remove" @click="confirmRemove">{{ t('pj.confirmDelete') }}</ElButton>
          <ElButton size="small" :disabled="submitting" @click="removingId = null">{{ t('common.cancel') }}</ElButton>
        </div>
      </li>
    </ul>
    <p v-else class="repository-manager__empty">{{ t('pj.repoEmpty') }}</p>

    <div v-if="syncRepositories.length && workspaces.length" class="repository-manager__sync" data-testid="repository-sync-panel">
      <strong>{{ t('pj.repoSyncTitle') }}</strong>
      <p>{{ t('pj.repoSyncHint') }}</p>
      <div v-for="workspace in workspaces" :key="workspace.id" class="repository-manager__sync-row">
        <span>{{ workspace.name }}</span>
        <ElButton size="small" type="primary" :disabled="disabled" :data-testid="`repository-sync-${workspace.id}`" @click="syncWorkspace(workspace.id)">{{ t('pj.repoSyncAction') }}</ElButton>
      </div>
    </div>
  </section>
</template>

<style scoped lang="scss">
.repository-manager { display: grid; gap: 0.65rem; }
.repository-manager__heading, .repository-manager__sync-row, .repository-manager__row { display: flex; align-items: center; justify-content: space-between; gap: 0.65rem; }
.repository-manager__heading strong, .repository-manager__sync strong { color: var(--color-text-primary); font-size: 0.8rem; }
.repository-manager__heading p, .repository-manager__sync p { margin: 0.25rem 0 0; color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.45; }
.repository-manager__list { display: grid; gap: 0.45rem; margin: 0; padding: 0; list-style: none; }
.repository-manager__row { position: relative; align-items: flex-start; padding: 0.65rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.repository-manager__summary { display: grid; min-width: 0; flex: 1; gap: 0.2rem; }
.repository-manager__summary strong { color: var(--color-text-primary); font-size: 0.76rem; }
.repository-manager__summary small, .repository-manager__fields small { overflow: hidden; color: var(--color-text-muted); font-size: 0.64rem; text-overflow: ellipsis; white-space: nowrap; }
.repository-manager__summary em { width: fit-content; color: var(--color-text-muted); font-size: 0.62rem; font-style: normal; }
.repository-manager__summary em.is-ready { color: var(--color-accent); }
.repository-manager__summary em.is-failed { color: var(--color-danger); }
.repository-manager__fields { display: grid; min-width: 0; flex: 1; gap: 0.4rem; }
.repository-manager__actions { display: flex; flex: 0 0 auto; gap: 0.3rem; }
.repository-manager__confirm { display: flex; align-items: center; flex-wrap: wrap; gap: 0.35rem; width: 100%; color: var(--color-danger); font-size: 0.66rem; }
.repository-manager__error { margin: 0; padding: 0.45rem 0.6rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.68rem; }
.repository-manager__empty { margin: 0; color: var(--color-text-muted); font-size: 0.7rem; }
.repository-manager__sync { display: grid; gap: 0.4rem; padding: 0.7rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-md); background: var(--color-accent-soft); }
.repository-manager__sync-row { color: var(--color-text-primary); font-size: 0.72rem; }
code { color: var(--color-accent); }
</style>

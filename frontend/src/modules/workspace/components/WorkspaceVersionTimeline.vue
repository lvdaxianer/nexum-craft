<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElButton, ElDrawer, ElInput, ElPagination } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import WorkspaceDiffPanel from './WorkspaceDiffPanel.vue'
import { useWorkspaceVersions } from '../composables/useWorkspaceVersions'
import type { WorkspaceSyncScope, WorkspaceVersionSummary } from '../api'
import { useI18n } from '@/i18n'

const { t, locale } = useI18n()

interface Props {
  workspaceId: string
  embedded?: boolean
}
const props = withDefaults(defineProps<Props>(), { embedded: false })

const versionsState = useWorkspaceVersions(props.workspaceId)
const { scopeDir, page, pageSize, response, versions, isLoading, errorMessage, operation } = versionsState
const showCreateDialog = ref(false)
const createLabel = ref('')
const createError = ref('')
const restoreVersion = ref<WorkspaceVersionSummary | null>(null)
const restoreSnapshotCurrent = ref(true)
const restoreError = ref('')
const deleteVersion = ref<WorkspaceVersionSummary | null>(null)
const deleteReference = ref<HTMLElement | null>(null)
const deleteError = ref('')
const diffFrom = ref<'current' | `v${number}`>('current')
const diffTo = ref<'current' | `v${number}`>('current')

const manualVersions = computed(() => versionsState.versions.value.filter((version) => version.kind === 'manual'))
const versionCountLabel = computed(() => `${response.value.totalElements}/5`)
const latestVersionLabel = computed(() => versionsState.latestVersion.value ? `v${versionsState.latestVersion.value.versionNo}` : t('ws.versionLatestEmpty'))

function versionRef(version: WorkspaceVersionSummary) {
  return `v${version.versionNo}` as `v${number}`
}

function formatDate(value: string) {
  return new Intl.DateTimeFormat(locale.value === 'en' ? 'en-US' : 'zh-CN', { month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit' }).format(new Date(value))
}

function formatBytes(value: number) {
  if (value < 1024) return `${value} B`
  if (value < 1024 * 1024) return `${(value / 1024).toFixed(1)} KB`
  return `${(value / 1024 / 1024).toFixed(1)} MB`
}

async function createVersion() {
  if (versionsState.operation.value || !createLabel.value.trim() && createLabel.value.length > 128) return
  createError.value = ''
  try {
    await versionsState.create({ scopeDir: versionsState.scopeDir.value, label: createLabel.value })
    createLabel.value = ''
    showCreateDialog.value = false
  } catch (error) {
    createError.value = error instanceof Error ? error.message : t('ws.versionCreateFailed')
  }
}

function requestRestore(version: WorkspaceVersionSummary) {
  restoreVersion.value = version
  restoreSnapshotCurrent.value = true
  restoreError.value = ''
}

async function confirmRestore() {
  if (!restoreVersion.value) return
  restoreError.value = ''
  try {
    await versionsState.restore(restoreVersion.value.id, { snapshotCurrent: restoreSnapshotCurrent.value })
    restoreVersion.value = null
  } catch (error) {
    restoreError.value = error instanceof Error ? error.message : t('ws.versionRestoreFailed')
  }
}

function requestDelete(version: WorkspaceVersionSummary, event: MouseEvent) {
  deleteVersion.value = version
  deleteReference.value = event.currentTarget as HTMLElement
  deleteError.value = ''
}

function closeDelete() {
  if (!versionsState.operation.value) {
    deleteVersion.value = null
    deleteReference.value = null
  }
}

async function confirmDelete() {
  if (!deleteVersion.value) return
  deleteError.value = ''
  try {
    await versionsState.remove(deleteVersion.value.id)
    closeDelete()
  } catch (error) {
    deleteError.value = error instanceof Error ? error.message : t('ws.versionDeleteFailed')
  }
}

function compareWithCurrent(version: WorkspaceVersionSummary) {
  diffFrom.value = versionRef(version)
  diffTo.value = 'current'
}

function compareVersions(version: WorkspaceVersionSummary) {
  diffFrom.value = 'current'
  diffTo.value = versionRef(version)
}

function changeScope(scope: WorkspaceSyncScope) {
  void versionsState.changeScope(scope)
}

onMounted(() => { void versionsState.load(0) })
</script>

<template>
  <section class="workspace-version-timeline" aria-labelledby="workspace-version-title">
    <header class="workspace-version-timeline__header">
      <div>
        <p class="workspace-version-timeline__eyebrow">WORKSPACE / VERSION CONTROL</p>
        <h1 id="workspace-version-title">{{ t('ws.versionTimelineTitle') }}</h1>
        <p>{{ t('ws.versionTimelineDesc') }}</p>
      </div>
      <RouterLink v-if="!props.embedded" class="workspace-version-timeline__back" :to="`/workspaces/${props.workspaceId}/session`">{{ t('ws.backToWorkspace') }}</RouterLink>
    </header>

    <nav class="workspace-version-timeline__scopes" :aria-label="t('ws.managedDirsAria')">
        <button v-for="scope in (['references', 'artifacts'] as WorkspaceSyncScope[])" :key="scope" :class="{ 'is-active': scopeDir === scope }" type="button" @click="changeScope(scope)">
        {{ scope === 'references' ? t('ws.scopeReferences') : t('ws.scopeArtifacts') }}
      </button>
    </nav>

    <p v-if="errorMessage && !createError && !restoreError && !deleteError" class="workspace-version-timeline__error" role="alert">
      {{ errorMessage }} <ElButton link type="primary" @click="versionsState.load(page)">{{ t('common.retry') }}</ElButton>
    </p>

    <section data-testid="workspace-version-live" class="workspace-version-live">
      <div class="workspace-version-live__signal" aria-hidden="true"><span></span> LIVE</div>
      <div class="workspace-version-live__main">
        <span class="workspace-version-live__kicker">{{ t('ws.currentCopyKicker') }}</span>
        <h2>{{ t('ws.compareCurrentTitle', { label: latestVersionLabel }) }}</h2>
        <p>{{ t('ws.compareCurrentDesc') }}</p>
      </div>
      <div class="workspace-version-live__meta">
        <span>{{ t('ws.latestVersion', { label: latestVersionLabel }) }}</span>
        <span>{{ t('ws.versionCountPre', { label: versionCountLabel }) }}</span>
      </div>
      <ElButton data-testid="workspace-version-create" type="primary" @click="showCreateDialog = true">{{ t('ws.createVersion') }}</ElButton>
    </section>

    <section class="workspace-version-timeline__section">
      <header class="workspace-version-timeline__section-head">
        <div>
          <span class="workspace-version-timeline__eyebrow">MILESTONES</span>
          <h2>{{ t('ws.manualVersions') }}</h2>
        </div>
        <span data-testid="workspace-version-page-meta" class="workspace-version-timeline__count">{{ t('ws.versionCountPre', { label: versionCountLabel }) }}</span>
      </header>

      <ListSkeleton v-if="isLoading && !versions.length" variant="row" :count="3" />
      <p v-else-if="errorMessage && !versions.length" class="workspace-version-timeline__error" role="alert">{{ errorMessage }} <ElButton link type="primary" @click="versionsState.load(0)">{{ t('common.retry') }}</ElButton></p>
      <ListEmpty v-else-if="!versions.length" :title="t('ws.noVersions')" :description="t('ws.noVersionsDesc')" />
      <div v-else data-testid="workspace-version-list" class="workspace-version-list">
        <article v-for="version in versions" :key="version.id" :data-testid="`workspace-version-v${version.versionNo}`" class="workspace-version-card" :class="{ 'is-baseline': version.kind === 'baseline' }">
          <span class="workspace-version-card__node" aria-hidden="true">{{ version.kind === 'baseline' ? '◆' : '●' }}</span>
          <div class="workspace-version-card__main">
            <div class="workspace-version-card__title"><strong>v{{ version.versionNo }}</strong><span v-if="version.kind === 'baseline'" class="workspace-version-card__badge">{{ t('ws.baseline') }}</span><span v-else>{{ version.label || t('ws.unnamedVersion') }}</span></div>
            <p>{{ t('ws.versionMeta', { date: formatDate(version.createdAt), by: version.createdBy, count: version.fileCount, size: formatBytes(version.totalBytes) }) }}</p>
            <small v-if="version.kind === 'baseline'">{{ t('ws.baselineHint') }}</small>
          </div>
          <div class="workspace-version-card__actions">
            <ElButton size="small" @click="compareWithCurrent(version)">{{ t('ws.compareWithCurrent') }}</ElButton>
            <ElButton size="small" @click="compareVersions(version)">{{ t('ws.viewDiff') }}</ElButton>
            <ElButton data-testid="workspace-version-v1-restore" v-if="version.versionNo === 1" size="small" type="danger" plain @click="requestRestore(version)">{{ t('ws.restoreThis') }}</ElButton>
            <ElButton v-else size="small" type="danger" plain @click="requestRestore(version)">{{ t('ws.restoreThis') }}</ElButton>
            <ElButton :data-testid="`workspace-version-v${version.versionNo}-delete`" size="small" type="danger" text :disabled="version.kind === 'baseline'" @click="requestDelete(version, $event)">{{ t('common.delete') }}</ElButton>
          </div>
        </article>
      </div>
      <ElPagination v-if="response.totalPages > 1" :current-page="page + 1" :page-size="pageSize" :total="response.totalElements" layout="prev, pager, next" @current-change="(next) => versionsState.load(next - 1)" />
    </section>

    <WorkspaceDiffPanel :workspace-id="props.workspaceId" :scope-dir="scopeDir" :versions="versions" :from-ref="diffFrom" :to-ref="diffTo" />

    <ElDrawer v-model="showCreateDialog" :title="t('ws.createVersionTitle')" size="min(100%, 28rem)" destroy-on-close :close-on-click-modal="!versionsState.operation" :close-on-press-escape="!versionsState.operation">
      <div class="workspace-version-dialog" aria-live="polite">
        <p>{{ t('ws.createVersionDesc', { dir: scopeDir }) }}</p>
        <label for="workspace-version-label">{{ t('ws.versionLabel') }}</label>
        <ElInput id="workspace-version-label" v-model="createLabel" data-testid="workspace-version-label" maxlength="128" show-word-limit :placeholder="t('ws.versionLabelPlaceholder')" />
        <p v-if="createError" class="workspace-version-timeline__error" role="alert">{{ createError }}</p>
        <p v-if="createError.includes('上限') || createError.includes('数量')" class="workspace-version-dialog__hint">{{ t('ws.versionLimitHint') }}</p>
      </div>
      <template #footer>
        <ElButton :disabled="Boolean(operation)" @click="showCreateDialog = false">{{ t('common.cancel') }}</ElButton>
        <ElButton data-testid="workspace-version-create-submit" type="primary" :loading="operation === 'create'" @click="createVersion">{{ t('ws.confirmCreate') }}</ElButton>
      </template>
    </ElDrawer>

    <ElDrawer :model-value="Boolean(restoreVersion)" data-testid="workspace-version-restore-dialog" :title="t('ws.restoreTitle')" size="min(100%, 28rem)" destroy-on-close :close-on-click-modal="!operation" :close-on-press-escape="!operation" @close="restoreVersion = null">
      <div v-if="restoreVersion" class="workspace-version-dialog" aria-live="polite">
        <p class="workspace-version-dialog__danger">{{ t('ws.restoreDanger', { no: restoreVersion.versionNo }) }}</p>
        <label class="workspace-version-dialog__checkbox"><input v-model="restoreSnapshotCurrent" data-testid="workspace-version-snapshot-current" type="checkbox"> {{ t('ws.snapshotCurrent') }}</label>
        <p>{{ t('ws.restoreFiles', { count: restoreVersion.fileCount }) }}</p>
        <p v-if="restoreError" class="workspace-version-timeline__error" role="alert">{{ restoreError }}</p>
      </div>
      <template #footer>
        <ElButton :disabled="Boolean(operation)" @click="restoreVersion = null">{{ t('common.cancel') }}</ElButton>
        <ElButton data-testid="workspace-version-restore-submit" type="danger" :loading="operation === 'restore'" @click="confirmRestore">{{ t('ws.confirmRestore') }}</ElButton>
      </template>
    </ElDrawer>

    <ActionConfirmPopover :open="Boolean(deleteVersion)" :reference="deleteReference" :title="t('ws.deleteVersionTitle')" :description="deleteVersion ? t('ws.deleteVersionDesc', { no: deleteVersion.versionNo }) : ''" :submitting="operation === 'delete'" :error="deleteError" danger @close="closeDelete" @confirm="confirmDelete" />
  </section>
</template>

<style lang="scss" scoped>
.workspace-version-timeline { display: grid; gap: 1.25rem; }
.workspace-version-timeline__header, .workspace-version-timeline__section-head { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.workspace-version-timeline__eyebrow { margin: 0 0 0.45rem; color: var(--color-accent); font-size: 0.65rem; font-weight: 900; letter-spacing: 0.12em; }
.workspace-version-timeline h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.6rem, 3vw, 2.1rem); letter-spacing: -0.06em; }
.workspace-version-timeline h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 1.05rem; }
.workspace-version-timeline__header p:last-child { margin: 0.65rem 0 0; color: var(--color-text-secondary); font-size: 0.8rem; }
.workspace-version-timeline__back { color: var(--color-accent); font-size: 0.76rem; font-weight: 800; text-decoration: none; }
.workspace-version-timeline__scopes { display: flex; gap: 0.45rem; overflow-x: auto; border-bottom: 1px solid var(--color-border); }
.workspace-version-timeline__scopes button { padding: 0.65rem 0.8rem; border: 0; border-bottom: 2px solid transparent; color: var(--color-text-muted); background: transparent; cursor: pointer; font-size: 0.75rem; font-weight: 800; white-space: nowrap; }
.workspace-version-timeline__scopes button.is-active { border-bottom-color: var(--color-accent); color: var(--color-accent); }
.workspace-version-live { display: grid; grid-template-columns: auto minmax(0, 1fr) auto auto; align-items: center; gap: 1rem; padding: 1rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-lg); background: linear-gradient(105deg, var(--color-accent-soft), var(--color-surface)); }
.workspace-version-live__signal { align-self: start; color: var(--color-accent); font-size: 0.65rem; font-weight: 900; letter-spacing: 0.08em; white-space: nowrap; }
.workspace-version-live__signal span { display: inline-block; width: 0.5rem; height: 0.5rem; margin-right: 0.25rem; border-radius: 50%; background: var(--color-accent); box-shadow: 0 0 0 0.2rem var(--color-accent-soft-strong); }
.workspace-version-live__main { min-width: 0; }
.workspace-version-live__kicker { color: var(--color-text-muted); font-size: 0.68rem; }
.workspace-version-live h2 { margin: 0.35rem 0; font-size: 0.95rem; }
.workspace-version-live p { margin: 0; color: var(--color-text-secondary); font-size: 0.72rem; line-height: 1.5; }
.workspace-version-live__meta { display: grid; gap: 0.25rem; color: var(--color-text-muted); font-size: 0.68rem; text-align: right; }
.workspace-version-live :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.workspace-version-timeline__section { display: grid; gap: 0.85rem; }
.workspace-version-timeline__count { color: var(--color-text-muted); font-size: 0.7rem; }
.workspace-version-list { display: grid; gap: 0.65rem; }
.workspace-version-card { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 0.8rem; padding: 0.95rem 1rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.workspace-version-card.is-baseline { border-color: var(--color-warning-line); background: var(--color-warning-soft); }
.workspace-version-card__node { color: var(--color-accent); font-size: 0.8rem; }
.workspace-version-card.is-baseline .workspace-version-card__node { color: var(--color-warning); }
.workspace-version-card__main { min-width: 0; }
.workspace-version-card__title { display: flex; flex-wrap: wrap; align-items: center; gap: 0.45rem; color: var(--color-text-primary); font-size: 0.8rem; }
.workspace-version-card__title strong { font-size: 0.95rem; }
.workspace-version-card__badge { padding: 0.18rem 0.35rem; border-radius: 999px; color: var(--color-warning); background: var(--color-warning-soft); font-size: 0.62rem; font-weight: 900; }
.workspace-version-card__main p, .workspace-version-card__main small { display: block; margin: 0.32rem 0 0; color: var(--color-text-muted); font-size: 0.68rem; }
.workspace-version-card__main small { color: var(--color-warning); }
.workspace-version-card__actions { display: flex; flex-wrap: wrap; justify-content: end; gap: 0.3rem; }
.workspace-version-card__actions :deep(.el-button) { margin: 0; border-radius: var(--radius-sm); font-size: 0.67rem; }
.workspace-version-card__actions :deep(.el-button--danger.is-plain) { border-color: var(--color-danger-line); color: var(--color-danger); }
.workspace-version-timeline__error { margin: 0; padding: 0.7rem 0.8rem; border-radius: var(--radius-sm); color: var(--color-danger); background: var(--color-danger-soft); font-size: 0.75rem; }
.workspace-version-dialog { display: grid; gap: 0.75rem; color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.55; }
.workspace-version-dialog p { margin: 0; }
.workspace-version-dialog label:not(.workspace-version-dialog__checkbox) { color: var(--color-text-primary); font-weight: 800; }
.workspace-version-dialog__danger { color: var(--color-danger); }
.workspace-version-dialog__hint { color: var(--color-warning); }
.workspace-version-dialog__checkbox { display: flex; align-items: center; gap: 0.5rem; color: var(--color-text-primary); font-weight: 800; }
@media (max-width: 52rem) { .workspace-version-live { grid-template-columns: auto minmax(0, 1fr); } .workspace-version-live__meta { text-align: left; } .workspace-version-live > :last-child { grid-column: 2; justify-self: start; } .workspace-version-card { grid-template-columns: auto minmax(0, 1fr); } .workspace-version-card__actions { grid-column: 2; justify-content: start; } }
@media (max-width: 35rem) { .workspace-version-timeline__header { align-items: start; flex-direction: column; } .workspace-version-live { grid-template-columns: 1fr; } .workspace-version-live > :last-child, .workspace-version-card__actions { grid-column: auto; } .workspace-version-live__meta { text-align: left; } }
</style>

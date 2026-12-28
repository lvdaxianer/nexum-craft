<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import type { DiffInput } from 'dinghai-diff-viewer'
import { ElButton, ElPagination } from 'element-plus'
import DiffViewer from '@/components/diff/DiffViewer.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import { useWorkspaceDiff } from '../composables/useWorkspaceDiff'
import type { WorkspaceSyncScope, WorkspaceVersionRef, WorkspaceVersionSummary } from '../api'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  workspaceId: string
  scopeDir: WorkspaceSyncScope
  versions?: WorkspaceVersionSummary[]
  fromRef?: WorkspaceVersionRef
  toRef?: WorkspaceVersionRef
}
const props = withDefaults(defineProps<Props>(), { versions: () => [], fromRef: 'current', toRef: 'current' })
const scope = computed(() => props.scopeDir)
const from = ref<WorkspaceVersionRef>(props.fromRef)
const to = ref<WorkspaceVersionRef>(props.toRef)
const diff = useWorkspaceDiff(props.workspaceId, scope, from, to)
const { response: diffResponse, selectedPath, selectedFile, isLoading: diffIsLoading, isFileLoading, errorMessage, fileErrorMessage, page: diffPage, pageSize: diffPageSize } = diff

const versionOptions = computed<WorkspaceVersionRef[]>(() => {
  const values = props.versions.map((version) => `v${version.versionNo}` as `v${number}`)
  return values.length ? values : ['v1']
})
const selectedDiffInput = computed<DiffInput | null>(() => {
  const file = diff.selectedFile.value
  if (!file || file.binary || file.truncated) return null
  return {
    type: 'content',
    files: [{ path: file.path, oldContent: file.fromContent || '', newContent: file.toContent || '' }],
  }
})

watch(() => props.fromRef, (value) => { from.value = value })
watch(() => props.toRef, (value) => { to.value = value })

function changeFrom(value: string) { from.value = value as WorkspaceVersionRef }
function changeTo(value: string) { to.value = value as WorkspaceVersionRef }
function changePage(value: number) { void diff.load(value - 1) }
function formatBytes(value: number) { return value < 1024 ? `${value} B` : `${(value / 1024).toFixed(1)} KB` }
</script>

<template>
  <section class="workspace-diff-panel" aria-labelledby="workspace-diff-title">
    <header class="workspace-diff-panel__header">
      <div><span class="workspace-version-timeline__eyebrow">COMPARE / FILE DIFF</span><h2 id="workspace-diff-title">{{ t('ws.diffTitle') }}</h2></div>
      <div class="workspace-diff-panel__selectors" :aria-label="t('ws.diffSelectorsAria')">
        <label>{{ t('ws.diffFrom') }} <select data-testid="workspace-diff-from" :value="from" @change="changeFrom(($event.target as HTMLSelectElement).value)"><option value="current">{{ t('ws.currentCopy') }}</option><option v-for="version in versionOptions" :key="`from-${version}`" :value="version">{{ version }}</option></select></label>
        <span aria-hidden="true">→</span>
        <label>{{ t('ws.diffTo') }} <select data-testid="workspace-diff-to" :value="to" @change="changeTo(($event.target as HTMLSelectElement).value)"><option value="current">{{ t('ws.currentCopy') }}</option><option v-for="version in versionOptions" :key="`to-${version}`" :value="version">{{ version }}</option></select></label>
      </div>
    </header>

    <p v-if="errorMessage" class="workspace-diff-panel__error" role="alert">{{ errorMessage }} <ElButton link type="primary" @click="diff.load(diffPage)">{{ t('common.retry') }}</ElButton></p>
    <div data-testid="workspace-diff-files" class="workspace-diff-panel__files" aria-live="polite">
      <div v-if="diffIsLoading && !diffResponse.items.length" class="workspace-diff-panel__status">{{ t('ws.diffComputing') }}</div>
      <ListEmpty v-else-if="!diffResponse.items.length" :title="t('ws.diffIdenticalTitle')" :description="t('ws.diffIdenticalDesc')" />
      <button v-for="file in diffResponse.items" v-else :key="file.path" :data-testid="`workspace-diff-file-${file.path}`" class="workspace-diff-file" :class="{ 'is-selected': selectedPath === file.path }" type="button" @click="diff.selectFile(file.path)">
        <span class="workspace-diff-file__type" :class="`is-${file.changeType}`">{{ file.changeType === 'added' ? t('ws.changeAdded') : file.changeType === 'deleted' ? t('ws.changeDeleted') : t('ws.changeModified') }}</span>
        <span class="workspace-diff-file__path">{{ file.path }}</span>
        <span v-if="file.contentDeferred" class="workspace-diff-file__meta">{{ t('ws.diffOpenToInspect') }} · {{ formatBytes(file.sizeFrom) }} → {{ formatBytes(file.sizeTo) }}</span>
        <span v-else-if="file.binary" class="workspace-diff-file__meta">{{ t('ws.binaryMeta', { from: formatBytes(file.sizeFrom), to: formatBytes(file.sizeTo) }) }}</span>
        <span v-else class="workspace-diff-file__meta">+{{ file.addLines }} −{{ file.delLines }} · {{ formatBytes(file.sizeFrom) }} → {{ formatBytes(file.sizeTo) }}</span>
      </button>
    </div>
    <ElPagination v-if="diffResponse.totalPages > 1" :current-page="diffPage + 1" :page-size="diffPageSize" :total="diffResponse.totalElements" layout="prev, pager, next" @current-change="changePage" />

    <section class="workspace-diff-panel__content" aria-live="polite">
      <div v-if="isFileLoading" class="workspace-diff-panel__status">{{ t('ws.fileDiffLoading') }}</div>
      <p v-else-if="fileErrorMessage" class="workspace-diff-panel__error" role="alert">{{ fileErrorMessage }}</p>
      <p v-else-if="selectedFile?.binary" class="workspace-diff-panel__status">{{ t('ws.binaryFileHint') }}</p>
      <p v-else-if="selectedFile?.truncated" class="workspace-diff-panel__status">{{ t('ws.truncatedFileHint') }}</p>
      <DiffViewer v-else-if="selectedDiffInput" :input="selectedDiffInput" view="split" theme="light" />
      <p v-else class="workspace-diff-panel__status">{{ t('ws.selectFileHint') }}</p>
    </section>
  </section>
</template>

<style lang="scss" scoped>
.workspace-diff-panel { display: grid; gap: 0.85rem; min-width: 0; padding: 1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.workspace-diff-panel__header { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.workspace-diff-panel h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 1.05rem; }
.workspace-diff-panel__selectors { display: flex; align-items: center; gap: 0.45rem; color: var(--color-text-muted); font-size: 0.7rem; }
.workspace-diff-panel__selectors label { display: flex; align-items: center; gap: 0.3rem; }
.workspace-diff-panel__selectors select { max-width: 10rem; padding: 0.45rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); color: var(--color-text-primary); background: var(--color-surface); font-size: 0.7rem; }
.workspace-diff-panel__files { display: grid; gap: 0.35rem; }
.workspace-diff-file { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 0.55rem; padding: 0.65rem 0.7rem; border: 1px solid transparent; border-radius: var(--radius-sm); color: var(--color-text-primary); background: var(--color-surface-inset); cursor: pointer; text-align: left; }
.workspace-diff-file:hover, .workspace-diff-file.is-selected { border-color: var(--color-accent-line); background: var(--color-accent-soft); }
.workspace-diff-file__type { min-width: 2.2rem; font-size: 0.62rem; font-weight: 900; }
.workspace-diff-file__type.is-added { color: var(--color-success); } .workspace-diff-file__type.is-modified { color: var(--color-warning); } .workspace-diff-file__type.is-deleted { color: var(--color-danger); }
.workspace-diff-file__path { min-width: 0; overflow: hidden; font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.72rem; text-overflow: ellipsis; white-space: nowrap; }
.workspace-diff-file__meta { color: var(--color-text-muted); font-size: 0.65rem; white-space: nowrap; }
.workspace-diff-panel__content { display: flex; min-height: 20rem; overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-md); }
.workspace-diff-panel__content :deep(.diff-viewer) { min-height: 20rem; }
.workspace-diff-panel__status { display: grid; flex: 1; min-height: 12rem; place-items: center; padding: 1rem; color: var(--color-text-muted); font-size: 0.75rem; text-align: center; }
.workspace-diff-panel__error { margin: 0; padding: 0.65rem; color: var(--color-danger); background: var(--color-danger-soft); font-size: 0.73rem; }
@media (max-width: 48rem) { .workspace-diff-panel__header { align-items: start; flex-direction: column; } .workspace-diff-panel__selectors { flex-wrap: wrap; } .workspace-diff-file { grid-template-columns: auto minmax(0, 1fr); } .workspace-diff-file__meta { grid-column: 2; white-space: normal; } }
</style>

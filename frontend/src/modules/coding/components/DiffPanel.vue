<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { normalizeDiffInput, type DiffInput } from 'dinghai-diff-viewer'
import DiffViewer from '@/components/diff/DiffViewer.vue'
import {
  getWorkspaceDiffFileRequest,
  getWorkspaceDiffRequest,
  listWorkspaceVersionsRequest,
  type WorkspaceDiffContentResponse,
  type WorkspaceDiffFile,
  type WorkspaceSyncScope,
  type WorkspaceVersionRef,
  type WorkspaceVersionSummary,
} from '@/modules/workspace/api'
import { useCodingStore } from '../stores/coding.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()
const { activeFile } = storeToRefs(store)

const MANAGED_SCOPES = ['git', 'references', 'artifacts'] as const
type ManagedScope = (typeof MANAGED_SCOPES)[number]

function scopeOfPath(path: string): ManagedScope | null {
  const top = path.split('/')[0]
  return (MANAGED_SCOPES as readonly string[]).includes(top) ? top as ManagedScope : null
}

const scope = ref<ManagedScope>(scopeOfPath(activeFile.value?.path ?? '') ?? 'git')
const versions = ref<WorkspaceVersionSummary[]>([])
const fromRef = ref<WorkspaceVersionRef>('current')
const diffFiles = ref<WorkspaceDiffFile[]>([])
const selectedPath = ref('')
const selectedFile = ref<WorkspaceDiffContentResponse | null>(null)
const isLoading = ref(false)
const isFileLoading = ref(false)
const errorMessage = ref('')

const diffInput = computed<DiffInput | null>(() => {
  const file = selectedFile.value
  if (!file || file.binary || file.truncated) return null
  return normalizeDiffInput({
    type: 'content',
    files: [{ path: selectedFullPath(file.path), oldContent: file.fromContent ?? '', newContent: file.toContent ?? '' }],
  })
})

function selectedFullPath(relativeScopePath: string): string {
  return `${scope.value}/${relativeScopePath}`
}

function scopeRequestType(): WorkspaceSyncScope {
  return scope.value as WorkspaceSyncScope
}

function changeFromRef(value: string) {
  fromRef.value = value as WorkspaceVersionRef
  void loadDiffList()
}

let loadSequence = 0
let fileSequence = 0

async function loadDiffList() {
  const sequence = ++loadSequence
  fileSequence++
  isLoading.value = true
  isFileLoading.value = false
  errorMessage.value = ''
  selectedFile.value = null
  selectedPath.value = ''
  try {
    const data = await getWorkspaceDiffRequest(props.workspaceId, {
      scopeDir: scopeRequestType(),
      from: fromRef.value,
      to: 'current',
      page: 0,
      size: 100,
    })
    if (sequence !== loadSequence) return
    diffFiles.value = data.items
    const activeScopePath = activeFile.value?.path
      ? (activeFile.value.path.startsWith(`${scope.value}/`) ? activeFile.value.path.slice(scope.value.length + 1) : '')
      : ''
    const preferred = data.items.find((item) => item.path === activeScopePath)?.path ?? data.items[0]?.path
    if (preferred) await selectDiffFile(preferred)
  } catch (error) {
    if (sequence !== loadSequence) return
    diffFiles.value = []
    errorMessage.value = error instanceof Error ? error.message : t('cd.diffLoadListFailed')
  } finally {
    if (sequence === loadSequence) isLoading.value = false
  }
}

async function selectDiffFile(path: string) {
  const sequence = ++fileSequence
  selectedPath.value = path
  selectedFile.value = null
  isFileLoading.value = true
  try {
    const data = await getWorkspaceDiffFileRequest(props.workspaceId, {
      scopeDir: scopeRequestType(),
      from: fromRef.value,
      to: 'current',
      path,
    })
    if (sequence === fileSequence) selectedFile.value = data
  } catch (error) {
    if (sequence === fileSequence) errorMessage.value = error instanceof Error ? error.message : t('cd.diffLoadFileFailed')
  } finally {
    if (sequence === fileSequence) isFileLoading.value = false
  }
}

async function initScope(nextScope: ManagedScope) {
  scope.value = nextScope
  const nextSequence = ++loadSequence
  isLoading.value = true
  errorMessage.value = ''
  try {
    const data = await listWorkspaceVersionsRequest(props.workspaceId, scopeRequestType(), 0, 20)
    if (nextSequence !== loadSequence) return
    versions.value = [...data.items].sort((a, b) => b.versionNo - a.versionNo)
    fromRef.value = versions.value.length ? `v${versions.value[0].versionNo}` as WorkspaceVersionRef : 'current'
    await loadDiffList()
  } catch (error) {
    if (nextSequence !== loadSequence) return
    versions.value = []
    fromRef.value = 'current'
    errorMessage.value = error instanceof Error ? error.message : t('cd.diffLoadBaselineFailed')
    isLoading.value = false
  }
}

watch(scope, (next, previous) => {
  if (next !== previous) void initScope(next)
})

watch(() => activeFile.value?.path, (path) => {
  if (!path) return
  const nextScope = scopeOfPath(path)
  if (nextScope && nextScope !== scope.value) {
    scope.value = nextScope
    return
  }
  if (nextScope === scope.value) {
    const relative = path.slice(scope.value.length + 1)
    if (diffFiles.value.some((item) => item.path === relative) && selectedPath.value !== relative) {
      void selectDiffFile(relative)
    }
  }
})

void initScope(scope.value)

onBeforeUnmount(() => {
  loadSequence++
  fileSequence++
})
</script>

<template>
  <section class="diff-panel panel-surface" aria-labelledby="diff-title">
    <div class="panel-heading">
      <div><span class="panel-kicker">CHANGESET / {{ props.workspaceId }}</span><h2 id="diff-title">{{ t('cd.diffTitle') }}</h2></div>
      <button type="button" class="diff-refresh" data-testid="diff-refresh" :disabled="isLoading" @click="loadDiffList">{{ t('common.refresh') }}</button>
    </div>
    <div class="diff-toolbar">
      <label>{{ t('cd.directory') }}
        <select v-model="scope" data-testid="diff-scope">
          <option v-for="item in MANAGED_SCOPES" :key="item" :value="item">{{ item }}</option>
        </select>
      </label>
      <label>{{ t('cd.baseline') }}
        <select :value="fromRef" data-testid="diff-from" @change="changeFromRef(($event.target as HTMLSelectElement).value)">
          <option value="current" disabled>{{ t('cd.noVersionSelected') }}</option>
          <option v-for="item in versions" :key="item.id" :value="`v${item.versionNo}`">v{{ item.versionNo }}<template v-if="item.label"> · {{ item.label }}</template></option>
        </select>
      </label>
      <span class="diff-target">→ {{ t('ws.currentCopy') }}</span>
    </div>
    <p v-if="!versions.length && !isLoading" class="diff-hint">{{ t('cd.diffNoBaselineHint') }}</p>
    <p v-else-if="errorMessage" class="diff-error" role="alert">{{ errorMessage }}</p>
    <p v-else-if="isLoading" class="diff-hint">{{ t('cd.diffComputing') }}</p>
    <p v-else-if="!diffFiles.length" class="diff-hint">{{ t('cd.diffNoChanges', { ref: fromRef }) }}</p>
    <template v-else>
      <div class="diff-file-list" role="list" :aria-label="t('cd.diffFilesAria')">
        <button
          v-for="item in diffFiles"
          :key="item.path"
          type="button"
          class="diff-file-item"
          :class="{ 'is-active': selectedPath === item.path }"
          :data-testid="`diff-file-${item.path}`"
          @click="selectDiffFile(item.path)"
        >
          <span class="diff-file-item__type">{{ item.changeType === 'added' ? t('ws.changeAdded') : item.changeType === 'deleted' ? t('ws.changeDeleted') : t('ws.changeModified') }}</span>
          <span class="diff-file-item__path">{{ item.path }}</span>
          <span class="diff-file-item__count">+{{ item.addLines }} −{{ item.delLines }}</span>
        </button>
      </div>
      <p v-if="isFileLoading" class="diff-hint">{{ t('cd.fileLoading') }}</p>
      <p v-else-if="selectedFile?.binary" class="diff-hint">{{ t('cd.binaryNoDiff') }}</p>
      <p v-else-if="selectedFile?.truncated" class="diff-hint">{{ t('cd.tooLarge') }}</p>
      <div v-else-if="diffInput" class="diff-body" data-testid="diff-content-body">
        <DiffViewer :input="diffInput" theme="light" />
      </div>
    </template>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.diff-panel { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.5rem; padding: 0.8rem 1rem; border-bottom: 1px solid var(--color-border); }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.1em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.9rem; }
.diff-refresh { padding: 0.25rem 0.6rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.7rem; }
.diff-toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; padding: 0.55rem 0.75rem; border-bottom: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.7rem; }
.diff-toolbar select { margin-left: 0.25rem; padding: 0.2rem 0.4rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-text-primary); font-size: 0.7rem; }
.diff-target { color: var(--color-accent); font-weight: 700; }
.diff-hint, .diff-error { margin: 0; padding: 0.9rem 0.85rem; color: var(--color-text-muted); font-size: 0.75rem; line-height: 1.6; }
.diff-error { color: var(--color-danger); }
.diff-file-list { display: flex; max-height: 9rem; flex-direction: column; gap: 0.2rem; padding: 0.4rem 0.5rem; border-bottom: 1px solid var(--color-border); overflow-y: auto; }
.diff-file-item { display: flex; align-items: center; gap: 0.45rem; padding: 0.32rem 0.45rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.7rem; text-align: left; }
.diff-file-item:hover, .diff-file-item.is-active { background: var(--color-accent-soft); color: var(--color-text-primary); }
.diff-file-item__type { flex: 0 0 auto; color: var(--color-accent); font-size: 0.62rem; font-weight: 700; }
.diff-file-item__path { overflow: hidden; flex: 1; font-family: ui-monospace, SFMono-Regular, monospace; text-overflow: ellipsis; white-space: nowrap; }
.diff-file-item__count { flex: 0 0 auto; color: var(--color-text-muted); font-size: 0.62rem; }
.diff-body { display: flex; min-height: 0; flex: 1; overflow: auto; background: var(--color-surface); }
</style>

<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { ElButton } from 'element-plus'
import ActionConfirmPopover from '@/components/feedback/ActionConfirmPopover.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useWorkspaceStore } from '../stores/workspace.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useWorkspaceStore()
const snapshots = computed(() => store.getSnapshots(props.workspaceId))
const isCreating = shallowRef(false)
const restoringSnapshotId = shallowRef<string | null>(null)
const confirmRestoreSnapshotId = shallowRef<string | null>(null)
const confirmRestoreReference = shallowRef<HTMLElement | null>(null)
const restoreError = shallowRef('')
const snapshotError = shallowRef('')
const isLoading = shallowRef(false)

async function loadSnapshots() {
  isLoading.value = true
  snapshotError.value = ''
  await store.loadSnapshots(props.workspaceId)
  snapshotError.value = store.errorMessage
  isLoading.value = false
}

onMounted(() => { void loadSnapshots() })

async function createSnapshot() {
  if (isCreating.value) return
  isCreating.value = true
  snapshotError.value = ''
  try {
    await store.createSnapshot(props.workspaceId, t('ws.snapshotName', { n: snapshots.value.length + 1 }))
  } catch (error) {
    snapshotError.value = error instanceof Error ? error.message : t('ws.snapshotCreateFailed')
  } finally {
    isCreating.value = false
  }
}

async function restoreSnapshot(snapshotId: string) {
  if (restoringSnapshotId.value) return
  restoringSnapshotId.value = snapshotId
  restoreError.value = ''
  try {
    await store.restoreSnapshot(props.workspaceId, snapshotId)
    closeRestoreConfirm()
  } catch (error) {
    restoreError.value = error instanceof Error ? error.message : t('ws.snapshotRestoreFailed')
  } finally {
    restoringSnapshotId.value = null
  }
}

function requestRestoreSnapshot(snapshotId: string, event: MouseEvent) {
  restoreError.value = ''
  confirmRestoreSnapshotId.value = snapshotId
  confirmRestoreReference.value = event.currentTarget as HTMLElement
}

function closeRestoreConfirm(): void {
  confirmRestoreSnapshotId.value = null
  confirmRestoreReference.value = null
}
</script>

<template>
  <section class="snapshot-panel">
    <div class="snapshot-panel__heading">
      <div>
        <span class="detail-card__kicker">SAFE POINTS</span>
        <h2>{{ t('ws.snapshotTitle') }}</h2>
      </div>
      <ElButton :disabled="isCreating" @click="createSnapshot">
        {{ isCreating ? t('ws.snapshotCreating') : t('ws.snapshotCreate') }}
      </ElButton>
    </div>
    <p v-if="snapshotError" class="snapshot-empty snapshot-error" role="alert">{{ snapshotError }} <ElButton link @click="loadSnapshots">{{ t('common.retry') }}</ElButton></p>
    <div v-if="snapshots.length" class="snapshot-list">
      <div v-for="snapshot in snapshots" :key="snapshot.id" class="snapshot-row">
        <span class="snapshot-row__icon" aria-hidden="true">◇</span>
        <span class="snapshot-row__main"><strong>{{ snapshot.name }}</strong><small>{{ snapshot.createdAt }} · {{ snapshot.size }}</small></span>
        <ElButton :disabled="Boolean(restoringSnapshotId)" @click="requestRestoreSnapshot(snapshot.id, $event)">{{ restoringSnapshotId === snapshot.id ? t('ws.snapshotRestoring') : t('ws.snapshotRestore') }}</ElButton>
      </div>
    </div>
    <div v-else-if="isLoading" class="snapshot-loading"><ListSkeleton variant="row" :count="3" /></div>
    <p v-else-if="!snapshotError" class="snapshot-empty">{{ t('ws.snapshotEmpty') }}</p>
    <ActionConfirmPopover
      :open="Boolean(confirmRestoreSnapshotId)"
      :reference="confirmRestoreReference"
      :title="t('ws.snapshotRestoreTitle')"
      :description="t('ws.snapshotRestoreDesc')"
      :submitting="Boolean(restoringSnapshotId)"
      :error="restoreError"
      danger
      @close="closeRestoreConfirm"
      @confirm="confirmRestoreSnapshotId && restoreSnapshot(confirmRestoreSnapshotId)"
    />
  </section>
</template>

<style lang="scss" scoped>
.snapshot-panel { padding: 1.15rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.snapshot-panel__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding-bottom: 0.85rem; border-bottom: 1px solid var(--color-border); }
.detail-card__kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.snapshot-panel h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.1rem; }
.snapshot-panel__heading button, .snapshot-row button { border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); cursor: pointer; font-size: 0.7rem; font-weight: 800; }
.snapshot-panel__heading button { padding: 0.55rem 0.7rem; }
.snapshot-panel button:disabled { cursor: wait; opacity: 0.6; }
.snapshot-list { display: grid; }
.snapshot-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 0.75rem; padding: 0.85rem 0; border-bottom: 1px solid var(--color-fill); }
.snapshot-row:last-child { border-bottom: 0; }
.snapshot-row__icon { color: var(--color-accent); }
.snapshot-row__main { display: grid; gap: 0.25rem; min-width: 0; }
.snapshot-row__main strong { color: var(--color-text-primary); font-size: 0.78rem; }
.snapshot-row__main small { color: var(--color-text-muted); font-size: 0.68rem; }
.snapshot-row button { padding: 0.4rem 0.55rem; background: transparent; }
.snapshot-empty { margin: 0; padding: 1.25rem 0 0.25rem; color: var(--color-text-muted); font-size: 0.78rem; }
.snapshot-loading { padding-top: 0.5rem; }
</style>

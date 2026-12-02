<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { useWorkspaceStore } from '../stores/workspace.store'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useWorkspaceStore()
const snapshots = computed(() => store.getSnapshots(props.workspaceId))
const isCreating = shallowRef(false)
const restoringSnapshotId = shallowRef<string | null>(null)

async function createSnapshot() {
  if (isCreating.value) return
  isCreating.value = true
  try {
    await new Promise((resolve) => window.setTimeout(resolve, 240))
    store.createSnapshot(props.workspaceId, `工作区快照 ${snapshots.value.length + 1}`)
  } finally {
    isCreating.value = false
  }
}

async function restoreSnapshot(snapshotId: string) {
  if (restoringSnapshotId.value) return
  restoringSnapshotId.value = snapshotId
  try {
    await new Promise((resolve) => window.setTimeout(resolve, 240))
    store.restoreSnapshot(props.workspaceId, snapshotId)
  } finally {
    restoringSnapshotId.value = null
  }
}
</script>

<template>
  <section class="snapshot-panel">
    <div class="snapshot-panel__heading">
      <div>
        <span class="detail-card__kicker">SAFE POINTS</span>
        <h2>工作区快照</h2>
      </div>
      <button type="button" :disabled="isCreating" @click="createSnapshot">
        {{ isCreating ? '创建中…' : '创建快照' }}
      </button>
    </div>
    <div v-if="snapshots.length" class="snapshot-list">
      <div v-for="snapshot in snapshots" :key="snapshot.id" class="snapshot-row">
        <span class="snapshot-row__icon" aria-hidden="true">◇</span>
        <span class="snapshot-row__main"><strong>{{ snapshot.name }}</strong><small>{{ snapshot.createdAt }} · {{ snapshot.size }}</small></span>
        <button type="button" :disabled="Boolean(restoringSnapshotId)" @click="restoreSnapshot(snapshot.id)">{{ restoringSnapshotId === snapshot.id ? '恢复中…' : '恢复' }}</button>
      </div>
    </div>
    <p v-else class="snapshot-empty">还没有快照，先保存一个可恢复的工作节点。</p>
  </section>
</template>

<style lang="scss" scoped>
.snapshot-panel { padding: 1.15rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.snapshot-panel__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding-bottom: 0.85rem; border-bottom: 1px solid var(--color-border); }
.detail-card__kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.snapshot-panel h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.1rem; }
.snapshot-panel__heading button, .snapshot-row button { border: 1px solid rgba(110, 231, 183, 0.25); border-radius: var(--radius-sm); background: rgba(110, 231, 183, 0.08); color: var(--color-accent); cursor: pointer; font-size: 0.7rem; font-weight: 800; }
.snapshot-panel__heading button { padding: 0.55rem 0.7rem; }
.snapshot-panel button:disabled { cursor: wait; opacity: 0.6; }
.snapshot-list { display: grid; }
.snapshot-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: 0.75rem; padding: 0.85rem 0; border-bottom: 1px solid rgba(148, 163, 184, 0.1); }
.snapshot-row:last-child { border-bottom: 0; }
.snapshot-row__icon { color: var(--color-accent); }
.snapshot-row__main { display: grid; gap: 0.25rem; min-width: 0; }
.snapshot-row__main strong { color: var(--color-text-primary); font-size: 0.78rem; }
.snapshot-row__main small { color: var(--color-text-muted); font-size: 0.68rem; }
.snapshot-row button { padding: 0.4rem 0.55rem; background: transparent; }
.snapshot-empty { margin: 0; padding: 1.25rem 0 0.25rem; color: var(--color-text-muted); font-size: 0.78rem; }
</style>

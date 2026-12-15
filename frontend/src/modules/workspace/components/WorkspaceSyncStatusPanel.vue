<script setup lang="ts">
import { computed } from 'vue'
import { ElButton } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useWorkspaceSyncStatus } from '../composables/useWorkspaceSyncStatus'
import type { WorkspaceSyncStatusRecord } from '../api'

interface Props { workspaceId: string }

const props = defineProps<Props>()
const emit = defineEmits<{ openVersions: [] }>()
const { statuses, initialLoading, isRefreshing, errorMessage, retryingScope, loadStatus, retryScope } = useWorkspaceSyncStatus(props.workspaceId)

const statusLabels = {
  synced: '已同步',
  syncing: '同步中',
  failed: '同步失败',
} as const

const overallStatus = computed(() => {
  if (statuses.value.some((status) => status.state === 'failed')) return '存在失败'
  if (statuses.value.some((status) => status.state === 'syncing')) return '同步中'
  return '已同步'
})

function scopeLabel(scopeDir: WorkspaceSyncStatusRecord['scopeDir']): string {
  return scopeDir === 'references' ? 'references/' : 'artifacts/'
}

function formatLastSyncedAt(value: string | null): string {
  if (!value) return '尚未形成同步点'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '最近同步时间未知'
  return `最近同步 ${new Intl.DateTimeFormat('zh-CN', { hour: '2-digit', minute: '2-digit' }).format(date)}`
}
</script>

<template>
  <section class="sync-status-panel" aria-labelledby="workspace-sync-status-title">
    <div class="sync-status-panel__heading">
      <div>
        <span class="detail-card__kicker">AUTO BACKUP</span>
        <h2 id="workspace-sync-status-title">自动同步</h2>
      </div>
      <span class="sync-status-panel__overall" role="status" aria-live="polite">{{ overallStatus }}</span>
    </div>
    <p class="sync-status-panel__hint">内容已持久化到独立存储，磁盘故障可从最近同步点恢复。</p>

    <div v-if="initialLoading" class="sync-status-loading" data-testid="sync-status-loading">
      <ListSkeleton variant="row" :count="2" />
    </div>
    <div v-else class="sync-status-list" data-testid="sync-status-list">
      <article v-for="status in statuses" :key="status.scopeDir" class="sync-status-card" :class="`sync-status-card--${status.state}`" :data-testid="`sync-status-${status.scopeDir}`">
        <div class="sync-status-card__main">
          <div class="sync-status-card__title">
            <span class="sync-status-card__dot" aria-hidden="true"></span>
            <strong>{{ scopeLabel(status.scopeDir) }}</strong>
            <span class="sync-status-card__state">{{ statusLabels[status.state] }}</span>
          </div>
          <small>{{ formatLastSyncedAt(status.lastSyncedAt) }}</small>
          <small v-if="status.pendingCount">{{ status.pendingCount }} 项等待同步</small>
          <small v-if="status.failedCount">{{ status.failedCount }} 项失败，状态会持续保留</small>
        </div>
        <ElButton
          v-if="status.state === 'failed'"
          link
          type="danger"
          :disabled="retryingScope !== null"
          :loading="retryingScope === status.scopeDir"
          :data-testid="`sync-retry-${status.scopeDir}`"
          @click="retryScope(status.scopeDir)"
        >重试</ElButton>
      </article>
    </div>

    <p v-if="errorMessage" class="sync-status-panel__error" data-testid="sync-status-error" role="alert">
      {{ errorMessage }}
      <ElButton link type="danger" :disabled="isRefreshing" @click="loadStatus">重试加载</ElButton>
    </p>
    <div class="sync-status-panel__footer">
      <button class="sync-status-panel__versions" type="button" data-testid="workspace-version-entry" @click="emit('openVersions')">版本管理 →</button>
      <span class="sync-status-panel__polling">页面可见时每 10 秒自动刷新</span>
      <ElButton link :loading="isRefreshing" :disabled="isRefreshing" data-testid="sync-status-refresh" @click="loadStatus">刷新</ElButton>
    </div>
  </section>
</template>

<style lang="scss" scoped>
.sync-status-panel { display: grid; gap: 0.65rem; padding: 1.15rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.sync-status-panel__heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding-bottom: 0.75rem; border-bottom: 1px solid var(--color-border); }
.detail-card__kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.sync-status-panel h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.1rem; }
.sync-status-panel__overall { color: var(--color-accent); font-size: 0.68rem; font-weight: 800; }
.sync-status-panel__hint { margin: 0; color: var(--color-text-muted); font-size: 0.7rem; line-height: 1.5; }
.sync-status-list { display: grid; gap: 0.5rem; }
.sync-status-card { display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; padding: 0.75rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.sync-status-card__main { display: grid; min-width: 0; gap: 0.22rem; }
.sync-status-card__title { display: flex; align-items: center; gap: 0.45rem; min-width: 0; }
.sync-status-card__title strong { color: var(--color-text-primary); font-size: 0.78rem; }
.sync-status-card__state { color: var(--color-text-muted); font-size: 0.65rem; }
.sync-status-card__dot { width: 0.48rem; height: 0.48rem; flex: 0 0 auto; border-radius: 50%; background: var(--color-accent); }
.sync-status-card--syncing .sync-status-card__dot { background: var(--color-info); box-shadow: 0 0 0 0.2rem var(--color-info-soft); }
.sync-status-card--failed { border-color: var(--color-danger-line); background: var(--color-danger-soft); }
.sync-status-card--failed .sync-status-card__dot { background: var(--color-danger); }
.sync-status-card small { color: var(--color-text-muted); font-size: 0.65rem; }
.sync-status-card button { flex: 0 0 auto; }
.sync-status-panel__error { margin: 0; color: var(--color-danger); font-size: 0.7rem; }
.sync-status-panel__footer { display: flex; align-items: center; gap: 0.75rem; }
.sync-status-panel__versions { flex: 0 0 auto; padding: 0; border: 0; background: transparent; color: var(--color-accent); cursor: pointer; font: inherit; font-size: 0.65rem; font-weight: 800; text-decoration: none; }
.sync-status-panel__versions:hover { text-decoration: underline; }
.sync-status-panel__polling { color: var(--color-text-muted); font-size: 0.62rem; }
.sync-status-panel__footer .sync-status-panel__polling { flex: 1; }
</style>

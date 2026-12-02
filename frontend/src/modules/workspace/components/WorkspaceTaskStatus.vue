<script setup lang="ts">
import { computed } from 'vue'
import { ElProgress } from 'element-plus'
import { useWorkspaceStore, workspaceTaskStatusLabels } from '../stores/workspace.store'

interface Props {
  workspaceId: string
}

const props = defineProps<Props>()
const store = useWorkspaceStore()
const task = computed(() => store.getWorkspaceById(props.workspaceId)?.agentTask)
const isPending = computed(() => store.isTaskPending(props.workspaceId))
const statusLabel = computed(() => task.value ? workspaceTaskStatusLabels[task.value.status] : '')

/**
 * 取消当前工作区任务。
 *
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function cancelTask() {
  void store.cancelTask(props.workspaceId)
}

/**
 * 重新提交失败或已取消的工作区任务。
 *
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function retryTask() {
  void store.retryTask(props.workspaceId)
}
</script>

<template>
  <article v-if="task" class="workspace-task" :class="`workspace-task--${task.status}`" data-task-status role="status" aria-live="polite">
    <div class="workspace-task__heading">
      <div>
        <span class="workspace-task__eyebrow">AGENT TASK</span>
        <strong class="workspace-task__title">{{ task.title }}</strong>
      </div>
      <span class="workspace-task__status">{{ statusLabel }}</span>
    </div>
    <div class="workspace-task__progress-row">
      <ElProgress :percentage="task.progress" :show-text="false" :stroke-width="5" />
      <strong>{{ task.progress }}%</strong>
    </div>
    <p>{{ task.message }}</p>
    <div v-if="task.canCancel || task.status === 'failed' || task.status === 'cancelled'" class="workspace-task__actions">
      <button
        v-if="task.canCancel && (task.status === 'queued' || task.status === 'processing')"
        data-action="task-cancel"
        type="button"
        :disabled="isPending"
        @click="cancelTask"
      >{{ isPending ? '处理中…' : '取消任务' }}</button>
      <button
        v-if="task.status === 'failed' || task.status === 'cancelled'"
        data-action="task-retry"
        type="button"
        :disabled="isPending"
        @click="retryTask"
      >{{ isPending ? '提交中…' : '重试任务' }}</button>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.workspace-task {
  display: grid;
  gap: 0.75rem;
  margin-top: 1rem;
  padding: 0.85rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: rgba(15, 23, 42, 0.48);
}

.workspace-task--processing { border-color: rgba(110, 231, 183, 0.32); }
.workspace-task--failed { border-color: rgba(251, 113, 133, 0.35); }
.workspace-task--cancelled { border-color: rgba(148, 163, 184, 0.28); }

.workspace-task__heading,
.workspace-task__progress-row,
.workspace-task__actions {
  display: flex;
  align-items: center;
}

.workspace-task__heading,
.workspace-task__progress-row { justify-content: space-between; gap: 0.75rem; }
.workspace-task__eyebrow { color: var(--color-text-muted); font-size: 0.58rem; font-weight: 800; letter-spacing: 0.1em; }
.workspace-task__title { display: block; margin-top: 0.25rem; color: var(--color-text-primary); font-size: 0.75rem; }
.workspace-task__status { color: var(--color-accent); font-size: 0.68rem; font-weight: 800; white-space: nowrap; }
.workspace-task--failed .workspace-task__status { color: var(--color-danger); }
.workspace-task--cancelled .workspace-task__status { color: var(--color-text-muted); }
.workspace-task__progress-row :deep(.el-progress) { flex: 1; }
.workspace-task__progress-row :deep(.el-progress-bar__outer) { background: rgba(148, 163, 184, 0.14); }
.workspace-task__progress-row strong { min-width: 2.4rem; color: var(--color-text-secondary); font-size: 0.68rem; text-align: right; }
.workspace-task p { margin: 0; color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.5; }
.workspace-task__actions { justify-content: flex-end; gap: 0.45rem; }
.workspace-task__actions button { padding: 0.42rem 0.6rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.66rem; font-weight: 800; }
.workspace-task__actions button:hover { border-color: var(--color-accent); color: var(--color-accent); }
.workspace-task__actions button:disabled { cursor: wait; opacity: 0.55; }

@media (max-width: 32rem) {
  .workspace-task__heading { align-items: flex-start; flex-direction: column; }
  .workspace-task__status { align-self: flex-start; }
}
</style>

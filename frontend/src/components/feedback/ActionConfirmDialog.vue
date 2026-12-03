<script setup lang="ts">
import { ElButton, ElDialog } from 'element-plus'

interface Props {
  open: boolean
  title: string
  description: string
  submitting: boolean
  danger?: boolean
}

defineProps<Props>()
const emit = defineEmits<{ close: []; confirm: [] }>()
</script>

<template>
  <ElDialog
    :model-value="open"
    :teleported="false"
    :show-close="false"
    :close-on-click-modal="!submitting"
    :close-on-press-escape="!submitting"
    class="action-confirm-dialog"
    @close="emit('close')"
  >
    <template #header>
      <span class="confirm-dialog__kicker">CONFIRM ACTION</span>
      <h2>{{ title }}</h2>
    </template>
    <p>{{ description }}</p>
    <template #footer>
      <div class="confirm-dialog__actions">
        <ElButton data-testid="action-confirm-cancel" :disabled="submitting" @click="emit('close')">取消</ElButton>
        <ElButton data-testid="action-confirm-submit" :type="danger ? 'danger' : 'primary'" :loading="submitting" :disabled="submitting" @click="emit('confirm')">{{ submitting ? '处理中…' : '确认' }}</ElButton>
      </div>
    </template>
  </ElDialog>
</template>

<style lang="scss" scoped>
.action-confirm-dialog :deep(.el-dialog) { width: min(100% - 2rem, 26rem); border: 1px solid var(--color-border-strong); border-radius: var(--radius-lg); background: var(--color-surface-raised); box-shadow: var(--shadow-xl); }
.action-confirm-dialog :deep(.el-dialog__header), .action-confirm-dialog :deep(.el-dialog__body), .action-confirm-dialog :deep(.el-dialog__footer) { padding-right: 1.25rem; padding-left: 1.25rem; }
.action-confirm-dialog :deep(.el-dialog__header) { padding-top: 1.25rem; padding-bottom: 0; }
.action-confirm-dialog :deep(.el-dialog__body) { padding-top: 0.8rem; padding-bottom: 0; }
.action-confirm-dialog :deep(.el-dialog__footer) { padding-top: 1.1rem; padding-bottom: 1.25rem; }
.confirm-dialog__kicker { color: var(--color-accent); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.12em; }
.action-confirm-dialog h2 { margin: 0.55rem 0 0; color: var(--color-text-primary); font-size: 1.05rem; }
.action-confirm-dialog p { margin: 0; color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }
.confirm-dialog__actions { display: flex; justify-content: flex-end; gap: 0.6rem; margin-top: 1.1rem; }
.confirm-dialog__actions :deep(.el-button) { min-height: 2.35rem; border-radius: var(--radius-sm); font-size: 0.72rem; font-weight: 800; }
.confirm-dialog__actions :deep(.el-button:not(.el-button--primary):not(.el-button--danger)) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
.confirm-dialog__actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.confirm-dialog__actions :deep(.el-button--danger) { border-color: var(--color-danger-line); background: transparent; color: var(--color-danger); }
@media (max-width: 40rem) { .action-confirm-dialog :deep(.el-dialog) { margin-top: 10vh; } }
</style>

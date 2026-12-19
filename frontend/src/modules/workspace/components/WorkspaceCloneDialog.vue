<script setup lang="ts">
import { reactive, watch } from 'vue'
import { ElButton, ElDrawer, ElInput, ElOption, ElSelect } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  open: boolean
  workspaceName: string
  projectType: 'git' | 'folder' | 'blank'
  currentBranch: string
  branches: string[]
  branchesLoading: boolean
  branchError: string
  error?: string
  submitting: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; confirm: [payload: { name: string; branch?: string }]; retryBranches: [] }>()
const form = reactive({ name: '', branch: '' })

watch(
  () => props.open,
  (open) => {
    if (open) {
      form.name = `${props.workspaceName}${t('ws.cloneNameSuffix')}`
      form.branch = props.currentBranch
    }
  },
  { immediate: true },
)

function confirm() {
  if (form.name.trim()) emit('confirm', { name: form.name.trim(), branch: props.projectType === 'git' ? form.branch.trim() : undefined })
}
</script>

<template>
  <ElDrawer
    :model-value="open"
    size="min(100%, 36rem)"
    destroy-on-close
    class="clone-dialog"
    :show-close="false"
    :teleported="false"
    :close-on-click-modal="!submitting"
    :close-on-press-escape="!submitting"
    @close="emit('close')"
  >
    <template #header>
      <div class="clone-dialog__heading">
        <div>
          <p>WORKSPACE FORK</p>
          <h2>{{ t('ws.cloneTitle') }}</h2>
        </div>
        <ElButton text :aria-label="t('ws.closeCloneDialog')" :disabled="submitting" @click="emit('close')">×</ElButton>
      </div>
    </template>
    <p class="clone-dialog__description">{{ t('ws.cloneDesc') }}</p>
    <label class="clone-dialog__field">
      <span>{{ t('ws.cloneNameLabel') }}</span>
      <ElInput v-model="form.name" autofocus />
    </label>
    <label v-if="projectType === 'git'" class="clone-dialog__field">
      <span>{{ t('ws.forkBranch') }}</span>
      <ElSelect v-model="form.branch" data-testid="clone-branch-select" :loading="branchesLoading" :disabled="branchesLoading || !branches.length">
        <ElOption v-for="branch in branches" :key="branch" :value="branch" :label="branch" />
      </ElSelect>
      <span v-if="branchError" class="clone-dialog__warning" role="status">
        {{ branchError }}{{ t('ws.branchRetrySuffix') }}
        <button type="button" class="clone-dialog__retry" @click="emit('retryBranches')">{{ t('common.retry') }}</button>。
      </span>
    </label>
    <p v-if="projectType !== 'git'" class="clone-dialog__mode-hint" role="status">
      {{ t('ws.noGitBranchHint') }}
    </p>
    <p v-if="error" class="clone-dialog__error" role="alert">{{ error }}</p>
    <template #footer>
      <div class="clone-dialog__actions">
        <ElButton :disabled="submitting" @click="emit('close')">{{ t('common.cancel') }}</ElButton>
        <ElButton data-testid="clone-confirm" type="primary" :loading="submitting" :disabled="submitting || (projectType === 'git' && !form.branch.trim())" @click="confirm">{{ submitting ? t('ws.clonePreparing') : t('ws.cloneConfirm') }}</ElButton>
      </div>
    </template>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.clone-dialog :deep(.el-drawer) {
  border-left: 1px solid var(--color-border-strong);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl);
}

.clone-dialog :deep(.el-drawer__header) {
  margin: 0;
  padding: 1.15rem 1.35rem;
}

.clone-dialog :deep(.el-drawer__body) {
  padding: 1.15rem 1.35rem;
}

.clone-dialog :deep(.el-drawer__footer) {
  padding: 0.95rem 1.35rem;
}

.clone-dialog__heading,
.clone-dialog__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.clone-dialog__heading p {
  margin: 0 0 0.45rem;
  color: var(--color-accent);
  font-size: 0.65rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.clone-dialog__heading h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.25rem;
}

.clone-dialog__heading :deep(.el-button) {
  padding: 0;
  color: var(--color-text-muted);
  font-size: 1.4rem;
  line-height: 1;
}

.clone-dialog__description {
  margin: 0 0 1.25rem;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.6;
}

.clone-dialog__field {
  display: grid;
  gap: 0.45rem;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  font-weight: 700;
}

.clone-dialog__field :deep(.el-input__wrapper) {
  min-height: 2.7rem;
  background: var(--color-surface-inset);
}

.clone-dialog__field :deep(.el-select__wrapper) {
  min-height: 2.7rem;
  background: var(--color-surface-inset);
}

.clone-dialog__warning {
  color: var(--color-warning);
  font-size: 0.7rem;
  font-weight: 500;
  line-height: 1.45;
}

.clone-dialog__error {
  margin: 1rem 0 0;
  color: var(--color-danger);
  font-size: 0.74rem;
  line-height: 1.45;
}

.clone-dialog__mode-hint {
  margin: 1rem 0 0;
  padding: 0.65rem 0.75rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-sm);
  background: var(--color-accent-soft);
  color: var(--color-text-secondary);
  font-size: 0.72rem;
  line-height: 1.5;
}

.clone-dialog__retry {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font: inherit;
  font-weight: 800;
  text-decoration: underline;
}

.clone-dialog__actions {
  justify-content: flex-end;
}

.clone-dialog__actions .el-button {
  min-height: 2.45rem;
  padding: 0 0.85rem;
  border-radius: var(--radius-md);
  font-weight: 700;
}

.clone-dialog__actions .el-button--primary {
  border: 0;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-weight: 800;
}

.clone-dialog__actions .el-button--primary:hover:not(:disabled) {
  background: var(--color-accent-strong);
}
</style>

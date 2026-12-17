<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElButton, ElDrawer, ElInput } from 'element-plus'
import { useWorkspaceStore } from '../stores/workspace.store'

interface Props {
  open: boolean
  workspaceId: string
  submitting: boolean
  error?: string
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; confirm: [name: string] }>()
const workspaceStore = useWorkspaceStore()
const workspaceName = computed(() => workspaceStore.getWorkspaceById(props.workspaceId)?.name ?? '')
const name = ref('')
const validationError = ref('')

watch(() => props.open, (open) => {
  if (open) {
    name.value = workspaceName.value
    validationError.value = ''
  }
}, { immediate: true })

watch(name, () => {
  validationError.value = ''
})

function confirm(): void {
  const normalizedName = name.value.trim()
  if (!normalizedName) {
    validationError.value = '请输入工作区名称。'
    return
  }
  emit('confirm', normalizedName)
}

function closeOnEscape(): void {
  if (!props.submitting) emit('close')
}
</script>

<template>
  <div v-if="open" class="workspace-rename-dialog" data-testid="workspace-rename-dialog" @keydown.esc="closeOnEscape">
    <ElDrawer
      :model-value="open"
      size="min(100%, 28rem)"
      destroy-on-close
      class="workspace-rename-dialog__panel"
      :show-close="false"
      :teleported="false"
      :close-on-click-modal="!submitting"
      :close-on-press-escape="!submitting"
      @close="emit('close')"
    >
      <template #header>
        <div class="workspace-rename-dialog__heading">
          <div>
            <p>WORKSPACE</p>
            <h2>重命名工作区</h2>
          </div>
          <ElButton text aria-label="关闭重命名对话框" :disabled="submitting" @click="emit('close')">×</ElButton>
        </div>
      </template>
      <p class="workspace-rename-dialog__description">修改名称后，项目抽屉、工作区标签和当前会话会同步更新。</p>
      <label class="workspace-rename-dialog__field">
        <span>工作区名称</span>
        <ElInput v-model="name" :disabled="submitting" autofocus maxlength="128" show-word-limit @keyup.enter="confirm" />
      </label>
      <p v-if="error || validationError" class="workspace-rename-dialog__error" role="alert">{{ error || validationError }}</p>
      <template #footer>
        <div class="workspace-rename-dialog__actions">
          <ElButton data-testid="rename-cancel" :disabled="submitting" @click="emit('close')">取消</ElButton>
          <ElButton data-testid="rename-confirm" type="primary" :loading="submitting" :disabled="submitting" @click="confirm">{{ submitting ? '保存中…' : '保存名称' }}</ElButton>
        </div>
      </template>
    </ElDrawer>
  </div>
</template>

<style lang="scss" scoped>
.workspace-rename-dialog :deep(.el-drawer) {
  border-left: 1px solid var(--color-border-strong);
  background: var(--color-surface);
  box-shadow: var(--shadow-xl);
}

.workspace-rename-dialog :deep(.el-drawer__header) {
  margin: 0;
  padding: 1.15rem 1.35rem;
}

.workspace-rename-dialog :deep(.el-drawer__body) {
  padding: 1.15rem 1.35rem;
}

.workspace-rename-dialog :deep(.el-drawer__footer) {
  padding: 0.95rem 1.35rem;
}

.workspace-rename-dialog__heading,
.workspace-rename-dialog__actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.workspace-rename-dialog__heading p {
  margin: 0 0 0.45rem;
  color: var(--color-accent);
  font-size: 0.65rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.workspace-rename-dialog__heading h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.25rem;
}

.workspace-rename-dialog__heading :deep(.el-button) {
  padding: 0;
  color: var(--color-text-muted);
  font-size: 1.4rem;
  line-height: 1;
}

.workspace-rename-dialog__description {
  margin: 0 0 1.25rem;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.6;
}

.workspace-rename-dialog__field {
  display: grid;
  gap: 0.45rem;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  font-weight: 700;
}

.workspace-rename-dialog__field :deep(.el-input__wrapper) {
  min-height: 2.7rem;
  background: var(--color-surface-inset);
}

.workspace-rename-dialog__error {
  margin: 1rem 0 0;
  color: var(--color-danger);
  font-size: 0.74rem;
  line-height: 1.45;
}

.workspace-rename-dialog__actions {
  justify-content: flex-end;
}

.workspace-rename-dialog__actions .el-button {
  min-height: 2.45rem;
  padding: 0 0.85rem;
  border-radius: var(--radius-md);
  font-weight: 700;
}

.workspace-rename-dialog__actions .el-button--primary {
  border: 0;
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-weight: 800;
}
</style>

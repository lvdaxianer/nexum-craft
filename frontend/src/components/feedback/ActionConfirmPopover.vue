<script setup lang="ts">
import { ElButton, ElPopover } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  open: boolean
  reference: HTMLElement | null
  title: string
  description: string
  submitting: boolean
  error?: string
  danger?: boolean
}

const props = defineProps<Props>()
const emit = defineEmits<{ close: []; confirm: [] }>()

function handleVisibilityChange(visible: boolean): void {
  if (!visible && !props.submitting) emit('close')
}
</script>

<template>
  <ElPopover
    v-if="open"
    :visible="open"
    :virtual-ref="reference || undefined"
    :virtual-triggering="true"
    trigger="click"
    placement="top-end"
    :width="288"
    :teleported="false"
    :persistent="true"
    :hide-after="0"
    :focus-on-show="true"
    role="dialog"
    popper-class="action-confirm-popover"
    @update:visible="handleVisibilityChange"
  >
    <div class="action-confirm-popover__content" aria-live="polite">
      <div class="action-confirm-popover__heading">
        <span class="action-confirm-popover__icon" aria-hidden="true">?</span>
        <strong>{{ title }}</strong>
      </div>
      <p :class="{ 'is-error': error }" :role="error ? 'alert' : undefined">{{ error || description }}</p>
      <div class="action-confirm-popover__actions">
        <ElButton data-testid="action-confirm-cancel" text :disabled="submitting" @click="emit('close')">{{ t('common.cancel') }}</ElButton>
        <ElButton data-testid="action-confirm-submit" :type="danger ? 'danger' : 'primary'" :loading="submitting" :disabled="submitting" @click="emit('confirm')">{{ submitting ? t('ws.taskProcessing') : t('mk.confirm') }}</ElButton>
      </div>
    </div>
    <template #reference>
      <span class="action-confirm-popover__virtual-reference" aria-hidden="true"></span>
    </template>
  </ElPopover>
</template>

<style lang="scss" scoped>
.action-confirm-popover__virtual-reference { display: none; }
.action-confirm-popover__content { display: grid; gap: 0.7rem; color: var(--color-text-primary); }
.action-confirm-popover__heading { display: flex; align-items: center; gap: 0.5rem; }
.action-confirm-popover__icon { display: grid; width: 1.35rem; height: 1.35rem; flex: 0 0 auto; place-items: center; border-radius: 50%; background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.78rem; font-weight: 900; }
.action-confirm-popover__heading strong { font-size: 0.78rem; line-height: 1.35; }
.action-confirm-popover__content p { margin: 0; color: var(--color-text-secondary); font-size: 0.7rem; line-height: 1.55; }
.action-confirm-popover__content p.is-error { color: var(--color-danger); }
.action-confirm-popover__actions { display: flex; justify-content: flex-end; gap: 0.4rem; }
.action-confirm-popover__actions :deep(.el-button) { min-height: 1.9rem; margin: 0; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 800; }
.action-confirm-popover__actions :deep(.el-button.is-text) { color: var(--color-text-secondary); }
.action-confirm-popover__actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.action-confirm-popover__actions :deep(.el-button--danger) { border-color: var(--color-danger); background: var(--color-danger); color: var(--color-surface); }
</style>

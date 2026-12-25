<script setup lang="ts">
import { computed } from 'vue'
import { ElIcon, ElMessage, ElTooltip } from 'element-plus'
import { Bell, BellFilled } from '@element-plus/icons-vue'
import { useSystemNotification } from '@/composables/useSystemNotification'
import { useI18n } from '@/i18n'

const { t } = useI18n()
const { permission, enabled, toggle } = useSystemNotification()

const isUnsupported = computed(() => permission.value === 'unsupported')
const isDenied = computed(() => permission.value === 'denied')
const isActive = computed(() => enabled.value && permission.value === 'granted')

const label = computed(() => isActive.value ? t('header.notifyEnabled') : t('header.notifyEnable'))
const tooltip = computed(() => {
  if (isUnsupported.value) return t('header.notifyUnsupported')
  if (isDenied.value) return t('header.notifyDenied')
  return isActive.value ? t('header.notifyTooltipDisable') : t('header.notifyTooltipEnable')
})

async function handleClick(): Promise<void> {
  if (isDenied.value) {
    ElMessage.warning(t('header.notifyDenied'))
    return
  }
  const wasActive = isActive.value
  const granted = await toggle()
  if (granted) ElMessage.success(t('header.notifyEnabledToast'))
  else if (wasActive) ElMessage.info(t('header.notifyTooltipDisable'))
}
</script>

<template>
  <ElTooltip :content="tooltip" placement="bottom">
    <button
      type="button"
      class="system-notify-toggle"
      :class="{ 'is-active': isActive }"
      data-testid="system-notify-toggle"
      :disabled="isUnsupported"
      :aria-pressed="isActive"
      :aria-label="label"
      @click="handleClick"
    >
      <ElIcon :size="17" aria-hidden="true">
        <BellFilled v-if="isActive" />
        <Bell v-else />
      </ElIcon>
      <span v-if="isActive" class="system-notify-toggle__dot" aria-hidden="true" />
    </button>
  </ElTooltip>
</template>

<style lang="scss" scoped>
.system-notify-toggle {
  position: relative;
  display: inline-grid;
  width: 2rem;
  height: 2rem;
  flex: 0 0 auto;
  place-items: center;
  padding: 0;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
  color: var(--color-text-secondary);
  cursor: pointer;
  transition: background-color 160ms ease, border-color 160ms ease, color 160ms ease;
}

.system-notify-toggle:hover:not(:disabled) {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.system-notify-toggle.is-active {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.system-notify-toggle:focus-visible {
  outline: 2px solid var(--color-accent);
  outline-offset: 2px;
}

.system-notify-toggle:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}

.system-notify-toggle__dot {
  position: absolute;
  top: 0.28rem;
  right: 0.28rem;
  width: 0.36rem;
  height: 0.36rem;
  border: 1px solid var(--color-surface);
  border-radius: 50%;
  background: var(--color-accent);
}
</style>

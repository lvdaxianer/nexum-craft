<script setup lang="ts">
import { computed } from 'vue'
import { ElButton, ElMessage, ElTooltip } from 'element-plus'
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
    <ElButton
      class="system-notify-toggle"
      data-testid="system-notify-toggle"
      size="small"
      :type="isActive ? 'success' : 'default'"
      :plain="!isActive"
      :icon="isActive ? BellFilled : Bell"
      :disabled="isUnsupported"
      :aria-pressed="isActive"
      @click="handleClick"
    >
      {{ label }}
    </ElButton>
  </ElTooltip>
</template>

<style lang="scss" scoped>
.system-notify-toggle {
  margin-left: 0;
  white-space: nowrap;
}
</style>

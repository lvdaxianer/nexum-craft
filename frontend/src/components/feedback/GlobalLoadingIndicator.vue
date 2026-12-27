<script setup lang="ts">
import { computed, onBeforeUnmount, watch } from 'vue'
import { ElLoading, type LoadingInstance } from 'element-plus'
import { globalLoadingText, globalLoadingVisible } from './global-loading'
import { useI18n } from '@/i18n'

const { locale, t } = useI18n()
const displayText = computed(() => globalLoadingText.value || t('cp.loading'))
let loadingInstance: LoadingInstance | null = null

function syncFullscreenLoading(visible: boolean): void {
  if (visible && !loadingInstance) {
    loadingInstance = ElLoading.service({
      fullscreen: true,
      lock: true,
      text: displayText.value,
      background: 'color-mix(in srgb, var(--color-surface) 80%, transparent)',
    })
    return
  }
  if (loadingInstance) {
    loadingInstance.setText(displayText.value)
    if (!visible) {
      loadingInstance.close()
      loadingInstance = null
    }
  }
}

watch([globalLoadingVisible, displayText], ([visible]) => {
  syncFullscreenLoading(visible)
}, { immediate: true })

watch(locale, () => {
  if (loadingInstance) loadingInstance.setText(displayText.value)
})

onBeforeUnmount(() => {
  loadingInstance?.close()
  loadingInstance = null
})
</script>

<template>
  <div
    class="global-loading-live"
    role="status"
    aria-live="polite"
  >{{ globalLoadingVisible ? displayText : '' }}</div>
</template>

<style lang="scss" scoped>
.global-loading-live {
  position: fixed;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}
</style>

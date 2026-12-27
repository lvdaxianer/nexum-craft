<script setup lang="ts">
import { onBeforeUnmount, watch } from 'vue'
import { ElLoading, type LoadingInstance } from 'element-plus'
import { globalLoadingVisible } from './global-loading'
import { useI18n } from '@/i18n'

const { t } = useI18n()
let loadingInstance: LoadingInstance | null = null

function syncFullscreenLoading(visible: boolean): void {
  if (visible && !loadingInstance) {
    loadingInstance = ElLoading.service({
      fullscreen: true,
      lock: true,
      text: t('cp.loading'),
      background: 'color-mix(in srgb, var(--color-surface) 80%, transparent)',
    })
    return
  }
  if (!visible && loadingInstance) {
    loadingInstance.close()
    loadingInstance = null
  }
}

watch(globalLoadingVisible, syncFullscreenLoading, { immediate: true })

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
  >{{ globalLoadingVisible ? t('cp.loading') : '' }}</div>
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

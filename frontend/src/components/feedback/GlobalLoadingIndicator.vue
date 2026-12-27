<script setup lang="ts">
import { computed, onBeforeUnmount, watch } from 'vue'
import { ElLoading, type LoadingInstance } from 'element-plus'
import { globalLoadingText, globalLoadingVisible } from './global-loading'
import { useI18n } from '@/i18n'

const LOADER_SVG = `
  <defs>
    <radialGradient id="nc-loader-halo-gradient">
      <stop class="nc-loader-halo-stop-start" offset="0%" />
      <stop class="nc-loader-halo-stop-end" offset="100%" />
    </radialGradient>
    <linearGradient id="nc-loader-arc-gradient" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop class="nc-loader-arc-stop-start" offset="0%" />
      <stop class="nc-loader-arc-stop-end" offset="100%" />
    </linearGradient>
  </defs>
  <circle class="nc-loader-halo" cx="32" cy="32" r="30" fill="url(#nc-loader-halo-gradient)" />
  <circle class="nc-loader-track" cx="32" cy="32" r="23" fill="none" />
  <circle class="nc-loader-arc" cx="32" cy="32" r="23" fill="none" />
  <circle class="nc-loader-inner" cx="32" cy="32" r="13" fill="none" />
  <circle class="nc-loader-core" cx="32" cy="32" r="4.5" />
`

const { locale, t } = useI18n()
const displayText = computed(() => globalLoadingText.value || t('cp.loading'))
let loadingInstance: LoadingInstance | null = null

function syncFullscreenLoading(visible: boolean): void {
  if (visible && !loadingInstance) {
    loadingInstance = ElLoading.service({
      fullscreen: true,
      lock: true,
      text: displayText.value,
      customClass: 'nc-global-loading',
      spinner: LOADER_SVG,
      svgViewBox: '0 0 64 64',
      background: 'color-mix(in srgb, var(--color-surface) 68%, transparent)',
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

<style lang="scss">
.el-loading-mask.nc-global-loading {
  backdrop-filter: blur(5px);
  -webkit-backdrop-filter: blur(5px);

  .el-loading-spinner {
    margin-top: -3rem;

    .circular {
      width: 4rem;
      height: 4rem;
      overflow: visible;
      animation: none;
    }

    p.el-loading-text {
      margin-top: 0.85rem;
      color: var(--color-text-secondary);
      font-size: 0.88rem;
      font-weight: 600;
      letter-spacing: 0.1em;
      animation: nc-loader-text-fade 1.8s ease-in-out infinite;
    }
  }

  .nc-loader-halo-stop-start {
    stop-color: var(--color-accent);
    stop-opacity: 0.26;
  }

  .nc-loader-halo-stop-end {
    stop-color: var(--color-accent);
    stop-opacity: 0;
  }

  .nc-loader-arc-stop-start {
    stop-color: var(--color-accent);
    stop-opacity: 0.1;
  }

  .nc-loader-arc-stop-end {
    stop-color: var(--color-accent);
    stop-opacity: 1;
  }

  .nc-loader-halo {
    transform-box: fill-box;
    transform-origin: center;
    animation: nc-loader-halo-pulse 2.2s ease-in-out infinite;
  }

  .nc-loader-track {
    stroke: var(--color-accent);
    stroke-opacity: 0.14;
    stroke-width: 2.5;
  }

  .nc-loader-arc {
    stroke: url(#nc-loader-arc-gradient);
    stroke-width: 3.5;
    stroke-linecap: round;
    stroke-dasharray: 64 84;
    transform-box: fill-box;
    transform-origin: center;
    animation: nc-loader-spin 1.25s cubic-bezier(0.45, 0.08, 0.55, 0.92) infinite;
  }

  .nc-loader-inner {
    stroke: var(--color-accent);
    stroke-opacity: 0.42;
    stroke-width: 2;
    stroke-linecap: round;
    stroke-dasharray: 26 56;
    transform-box: fill-box;
    transform-origin: center;
    animation: nc-loader-spin-reverse 1.9s linear infinite;
  }

  .nc-loader-core {
    fill: var(--color-accent);
    transform-box: fill-box;
    transform-origin: center;
    animation: nc-loader-core-breathe 1.4s ease-in-out infinite;
  }
}

@keyframes nc-loader-spin {
  to { transform: rotate(360deg); }
}

@keyframes nc-loader-spin-reverse {
  to { transform: rotate(-360deg); }
}

@keyframes nc-loader-halo-pulse {
  0%, 100% { transform: scale(0.86); opacity: 0.7; }
  50% { transform: scale(1.12); opacity: 1; }
}

@keyframes nc-loader-core-breathe {
  0%, 100% { transform: scale(1); opacity: 1; }
  50% { transform: scale(0.68); opacity: 0.6; }
}

@keyframes nc-loader-text-fade {
  0%, 100% { opacity: 0.55; }
  50% { opacity: 1; }
}

@media (prefers-reduced-motion: reduce) {
  .el-loading-mask.nc-global-loading .nc-loader-arc,
  .el-loading-mask.nc-global-loading .nc-loader-inner,
  .el-loading-mask.nc-global-loading .nc-loader-halo,
  .el-loading-mask.nc-global-loading .nc-loader-core,
  .el-loading-mask.nc-global-loading .el-loading-spinner p.el-loading-text {
    animation: none;
  }
}
</style>

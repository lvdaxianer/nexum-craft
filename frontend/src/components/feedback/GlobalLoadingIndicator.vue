<script setup lang="ts">
import { globalLoadingVisible } from './global-loading'
import { useI18n } from '@/i18n'

const { t } = useI18n()
</script>

<template>
  <div
    v-if="globalLoadingVisible"
    class="global-loading"
    role="status"
    aria-live="polite"
    :aria-label="t('cp.loading')"
  >
    <span class="global-loading__bar" aria-hidden="true"></span>
    <span class="global-loading__text">{{ t('cp.processing') }}</span>
  </div>
</template>

<style lang="scss" scoped>
.global-loading {
  position: fixed;
  z-index: 1200;
  top: 0;
  right: 0;
  left: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 2rem;
  padding: 0.45rem 1rem;
  border-bottom: 1px solid var(--color-accent-line);
  background: color-mix(in srgb, var(--color-accent-soft) 94%, white);
  color: var(--color-accent-strong);
  font-size: 0.7rem;
  font-weight: 800;
  pointer-events: none;
}

.global-loading__bar {
  width: 0.55rem;
  height: 0.55rem;
  margin-right: 0.45rem;
  border: 2px solid currentcolor;
  border-right-color: transparent;
  border-radius: 50%;
  animation: global-loading-spin 700ms linear infinite;
}

@keyframes global-loading-spin {
  to { transform: rotate(360deg); }
}

@media (prefers-reduced-motion: reduce) {
  .global-loading__bar { animation: none; }
}
</style>

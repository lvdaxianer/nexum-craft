<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  variant?: 'card' | 'row'
  count?: number
}

const props = withDefaults(defineProps<Props>(), { variant: 'row', count: 0 })

const placeholderCount = computed(() => props.count > 0 ? props.count : props.variant === 'card' ? 6 : 4)
const placeholders = computed(() => Array.from({ length: placeholderCount.value }, (_, index) => index))
</script>

<template>
  <div class="list-skeleton" :class="`list-skeleton--${variant}`" role="status" :aria-label="t('cp.loading')">
    <span class="list-skeleton__sr">{{ t('cp.loadingDots') }}</span>
    <div v-for="index in placeholders" :key="index" class="list-skeleton__item" aria-hidden="true">
      <template v-if="variant === 'card'">
        <span class="list-skeleton__block list-skeleton__block--icon"></span>
        <span class="list-skeleton__block list-skeleton__block--title"></span>
        <span class="list-skeleton__block list-skeleton__block--line"></span>
        <span class="list-skeleton__block list-skeleton__block--line is-short"></span>
      </template>
      <template v-else>
        <span class="list-skeleton__block list-skeleton__block--avatar"></span>
        <span class="list-skeleton__row-body">
          <span class="list-skeleton__block list-skeleton__block--title"></span>
          <span class="list-skeleton__block list-skeleton__block--line is-short"></span>
        </span>
        <span class="list-skeleton__block list-skeleton__block--meta"></span>
      </template>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.list-skeleton {
  display: grid;
  gap: 0.75rem;
}

.list-skeleton--card {
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 21.33rem), 1fr));
  gap: 1rem;
}

.list-skeleton__sr {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}

.list-skeleton__item {
  display: grid;
  min-width: 0;
}

.list-skeleton--card .list-skeleton__item {
  gap: 0.7rem;
  padding: 1.1rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.list-skeleton--row .list-skeleton__item {
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 0.75rem;
  padding: 0.7rem 0.75rem;
}

.list-skeleton__row-body {
  display: grid;
  min-width: 0;
  gap: 0.45rem;
}

.list-skeleton__block {
  display: block;
  border-radius: var(--radius-sm);
  background: linear-gradient(90deg, var(--color-fill) 25%, var(--color-fill-subtle) 50%, var(--color-fill) 75%);
  background-size: 200% 100%;
  animation: list-skeleton-shimmer 1.4s ease-in-out infinite;
}

.list-skeleton__block--icon {
  width: 1.8rem;
  height: 1.8rem;
}

.list-skeleton__block--avatar {
  width: 2rem;
  height: 2rem;
  border-radius: 50%;
}

.list-skeleton__block--title {
  width: 55%;
  height: 0.8rem;
}

.list-skeleton__block--line {
  width: 88%;
  height: 0.62rem;
}

.list-skeleton__block--line.is-short {
  width: 62%;
}

.list-skeleton__block--meta {
  width: 3.2rem;
  height: 0.62rem;
}

@keyframes list-skeleton-shimmer {
  0% { background-position: 120% 0; }
  100% { background-position: -80% 0; }
}

@media (prefers-reduced-motion: reduce) {
  .list-skeleton__block { animation: none; }
}

@media (max-width: 40rem) {
  .list-skeleton--card { grid-template-columns: 1fr; }
}
</style>

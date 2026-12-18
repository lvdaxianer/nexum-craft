<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from '@/i18n'

const route = useRoute()
const { t } = useI18n()
const title = computed(() => String(route.meta.title || t('notFound.title')))
</script>

<template>
  <section class="placeholder-page" aria-labelledby="placeholder-title">
    <p class="placeholder-page__eyebrow">{{ t('notFound.eyebrow') }}</p>
    <h1 id="placeholder-title">{{ title }}</h1>
    <p>{{ t('notFound.desc') }}</p>
    <RouterLink class="placeholder-page__link" to="/">{{ t('common.backHome') }} <span aria-hidden="true">→</span></RouterLink>
  </section>
</template>

<style lang="scss" scoped>
.placeholder-page {
  display: grid;
  min-height: 26rem;
  place-content: center;
  justify-items: start;
  padding: clamp(1.5rem, 5vw, 3.5rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-surface);
}

.placeholder-page__eyebrow {
  margin: 0 0 0.75rem;
  color: var(--color-text-muted);
  font-size: 0.73rem;
  font-weight: 700;
  letter-spacing: 0.13em;
}

.placeholder-page h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.6rem;
}

.placeholder-page p:not(.placeholder-page__eyebrow) {
  margin: 0.85rem 0 0;
  color: var(--color-text-secondary);
}

.placeholder-page__link {
  display: inline-flex;
  gap: 0.5rem;
  margin-top: 1.75rem;
  color: var(--color-accent);
  font-size: 0.87rem;
  font-weight: 600;
  text-decoration: none;
}
</style>

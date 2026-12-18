<script setup lang="ts">
import { Lock } from '@element-plus/icons-vue'
import { ElButton } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()
</script>

<template>
  <section class="forbidden-page" aria-labelledby="forbidden-title">
    <div class="forbidden-page__icon" aria-hidden="true"><Lock /></div>
    <p class="forbidden-page__eyebrow">{{ t('forbidden.eyebrow') }}</p>
    <h1 id="forbidden-title">{{ t('forbidden.title') }}</h1>
    <p class="forbidden-page__desc">{{ t('forbidden.desc') }}</p>
    <ElButton type="primary" @click="$router.push({ name: 'dashboard' })">{{ t('common.backHome') }}</ElButton>
  </section>
</template>

<style lang="scss" scoped>
.forbidden-page {
  display: grid;
  min-height: 24rem;
  place-content: center;
  justify-items: center;
  gap: 0.6rem;
  padding: 2rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  text-align: center;
}

.forbidden-page__icon {
  display: grid;
  width: 3rem;
  height: 3rem;
  margin-bottom: 0.35rem;
  place-items: center;
  border-radius: 50%;
  background: var(--color-surface-inset);
  color: var(--color-text-muted);
}

.forbidden-page__icon :deep(svg) {
  width: 1.4rem;
  height: 1.4rem;
}

.forbidden-page__eyebrow {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 0.73rem;
  font-weight: 700;
  letter-spacing: 0.14em;
}

.forbidden-page h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.47rem;
}

.forbidden-page__desc {
  max-width: 28rem;
  margin: 0 0 0.75rem;
  color: var(--color-text-secondary);
  font-size: 0.87rem;
  line-height: 1.6;
}
</style>

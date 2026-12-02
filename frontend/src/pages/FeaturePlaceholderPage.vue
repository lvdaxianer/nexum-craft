<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const title = computed(() => String(route.meta.title || '功能页面'))
</script>

<template>
  <section class="placeholder-page" aria-labelledby="placeholder-title">
    <p class="placeholder-page__eyebrow">NEXUM CRAFT / PROTOTYPE</p>
    <h1 id="placeholder-title">{{ title }}</h1>
    <p>页面骨架已接入，下一阶段将替换为完整的业务交互。</p>
    <RouterLink class="placeholder-page__link" to="/">返回工作台 <span aria-hidden="true">→</span></RouterLink>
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
  background:
    linear-gradient(120deg, rgba(110, 231, 183, 0.08), transparent 48%),
    rgba(17, 24, 39, 0.72);
}

.placeholder-page__eyebrow {
  margin: 0 0 0.75rem;
  color: var(--color-accent);
  font-size: 0.68rem;
  font-weight: 800;
  letter-spacing: 0.13em;
}

.placeholder-page h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(2rem, 6vw, 3.8rem);
  letter-spacing: -0.07em;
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
  font-size: 0.86rem;
  font-weight: 800;
  text-decoration: none;
}
</style>

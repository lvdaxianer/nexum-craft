<script setup lang="ts">
interface Props {
  label: string
  value: string
  hint: string
  tone: 'accent' | 'cool' | 'neutral'
}

defineProps<Props>()
</script>

<template>
  <article class="stat-card" :class="`stat-card--${tone}`">
    <span class="stat-card__label">{{ label }}</span>
    <strong>{{ value }}</strong>
    <p>{{ hint }}</p>
  </article>
</template>

<style lang="scss" scoped>
.stat-card {
  position: relative;
  min-width: 0;
  padding: 1.3rem 1.4rem 1.2rem;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel), var(--highlight-panel);
}

.stat-card::before {
  position: absolute;
  top: 0;
  right: 0;
  left: 0;
  height: 2px;
  background: var(--stat-accent);
  content: '';
  opacity: 0.85;
}

.stat-card--accent {
  --stat-accent: var(--color-accent);
}

.stat-card--cool {
  --stat-accent: var(--color-cool);
}

.stat-card--neutral {
  --stat-accent: var(--color-border-strong);
}

.stat-card__label {
  color: var(--color-text-muted);
  font-size: 0.7rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.stat-card strong {
  display: block;
  margin-top: 0.55rem;
  color: var(--color-text-primary);
  font-size: clamp(2rem, 4vw, 2.6rem);
  font-variant-numeric: tabular-nums;
  font-weight: 900;
  letter-spacing: -0.04em;
  line-height: 1;
}

.stat-card p {
  margin: 0.6rem 0 0;
  color: var(--color-text-secondary);
  font-size: 0.72rem;
}
</style>

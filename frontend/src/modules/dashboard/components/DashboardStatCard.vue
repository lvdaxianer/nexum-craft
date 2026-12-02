<script setup lang="ts">
interface Props {
  label: string
  value: string
  hint: string
  tone: 'accent' | 'blue' | 'pink'
}

defineProps<Props>()
</script>

<template>
  <article class="stat-card" :class="`stat-card--${tone}`">
    <div class="stat-card__topline">
      <span>{{ label }}</span>
      <span class="stat-card__pulse" aria-hidden="true"></span>
    </div>
    <strong>{{ value }}</strong>
    <p>{{ hint }}</p>
  </article>
</template>

<style lang="scss" scoped>
.stat-card {
  min-width: 0;
  padding: 1.15rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: rgba(17, 24, 39, 0.78);
}

.stat-card--accent {
  --stat-accent: var(--color-accent);
}

.stat-card--blue {
  --stat-accent: #93c5fd;
}

.stat-card--pink {
  --stat-accent: #f9a8d4;
}

.stat-card__topline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
}

.stat-card__pulse {
  width: 0.55rem;
  height: 0.55rem;
  border-radius: 50%;
  background: var(--stat-accent);
  box-shadow: 0 0 0 0.3rem color-mix(in srgb, var(--stat-accent) 12%, transparent);
}

.stat-card strong {
  display: block;
  margin-top: 1rem;
  color: var(--stat-accent);
  font-size: clamp(1.8rem, 4vw, 2.45rem);
  letter-spacing: -0.06em;
}

.stat-card p {
  margin: 0.45rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.72rem;
}
</style>

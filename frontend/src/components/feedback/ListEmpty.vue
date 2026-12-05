<script setup lang="ts">
interface Props {
  title: string
  description?: string
}

defineProps<Props>()
</script>

<template>
  <div class="list-empty" role="status">
    <span class="list-empty__icon" aria-hidden="true">◇</span>
    <strong>{{ title }}</strong>
    <span v-if="description" class="list-empty__description">{{ description }}</span>
    <div v-if="$slots.default" class="list-empty__action">
      <slot />
    </div>
  </div>
</template>

<style lang="scss" scoped>
.list-empty {
  display: grid;
  justify-items: center;
  gap: 0.45rem;
  padding: 3rem 1rem;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-lg);
  color: var(--color-text-secondary);
  text-align: center;
}

.list-empty__icon {
  color: var(--color-text-muted);
  font-size: 1.4rem;
}

.list-empty strong {
  color: var(--color-text-primary);
  font-size: 0.88rem;
}

.list-empty__description {
  max-width: 26rem;
  font-size: 0.76rem;
  line-height: 1.6;
}

.list-empty__action {
  margin-top: 0.6rem;
}

.list-empty__action :deep(a),
.list-empty__action :deep(button) {
  display: inline-flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.65rem 0.95rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.76rem;
  font-weight: 800;
  text-decoration: none;
}

.list-empty__action :deep(a:hover),
.list-empty__action :deep(button:hover) {
  background: var(--color-accent-soft-strong);
}
</style>

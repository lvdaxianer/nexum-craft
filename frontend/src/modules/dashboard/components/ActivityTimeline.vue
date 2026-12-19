<script setup lang="ts">
import { computed } from 'vue'
import { useDashboardStore } from '../stores/dashboard.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  activityIds: string[]
}

const props = defineProps<Props>()
const dashboardStore = useDashboardStore()
const activities = computed(() => props.activityIds.map((id) => dashboardStore.getActivityById(id)).filter(Boolean))
</script>

<template>
  <div class="activity-list">
    <article v-for="activity in activities" :key="activity?.id" class="activity-item">
      <span class="activity-item__dot" :class="`activity-item__dot--${activity?.tone}`" aria-hidden="true"></span>
      <div class="activity-item__content">
        <strong>{{ activity?.title }}</strong>
        <span>{{ activity?.detail }}</span>
      </div>
      <time>{{ activity?.timestamp }}</time>
    </article>
    <div v-if="!activities.length" class="activity-list__empty" role="status">{{ t('db.noActivity') }}</div>
  </div>
</template>

<style lang="scss" scoped>
.activity-list {
  display: grid;
  gap: 1rem;
}

.activity-list__empty {
  padding: 2rem 1rem;
  color: var(--color-text-muted);
  font-size: 0.75rem;
  text-align: center;
}

.activity-item {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 0.8rem;
}

.activity-item__dot {
  width: 0.55rem;
  height: 0.55rem;
  border-radius: 50%;
}

.activity-item__dot--accent {
  background: var(--color-accent);
}

.activity-item__dot--blue {
  background: var(--color-cool);
}

.activity-item__dot--muted {
  background: var(--color-text-muted);
}

.activity-item__content {
  display: grid;
  min-width: 0;
  gap: 0.22rem;
}

.activity-item__content strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.8rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.activity-item__content span,
.activity-item time {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}
</style>

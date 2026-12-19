<script setup lang="ts">
import { computed } from 'vue'
import { useDashboardStore } from '../stores/dashboard.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  projectIds: string[]
}

const props = defineProps<Props>()
const dashboardStore = useDashboardStore()
const projects = computed(() => props.projectIds.map((id) => dashboardStore.getProjectById(id)).filter(Boolean))

const typeLabels = {
  get git() { return t('ws.projectTypeGit') },
  get folder() { return t('ws.projectTypeFolder') },
  get blank() { return t('db.typeBlank') },
} as const
</script>

<template>
  <div class="project-list">
    <RouterLink
      v-for="project in projects"
      :key="project?.id"
      class="project-row"
      :to="`/projects/${project?.id}`"
    >
      <span class="project-row__accent" :style="{ background: project?.accent }" aria-hidden="true"></span>
      <span class="project-row__main">
        <strong>{{ project?.name }}</strong>
        <span>{{ typeLabels[project?.type || 'folder'] }} · {{ t('ws.wsCount', { count: project?.workspaceCount ?? 0 }) }}</span>
      </span>
      <span class="project-row__updated">{{ project?.updatedAt }}</span>
      <span class="project-row__arrow" aria-hidden="true">↗</span>
    </RouterLink>
    <div v-if="!projects.length" class="project-list__empty" role="status">{{ t('db.noProjects') }}</div>
  </div>
</template>

<style lang="scss" scoped>
.project-list {
  display: grid;
  gap: 0.55rem;
}

.project-list__empty {
  padding: 2rem 1rem;
  color: var(--color-text-muted);
  font-size: 0.75rem;
  text-align: center;
}

.project-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 0.8rem;
  min-width: 0;
  padding: 0.7rem 0.8rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  color: inherit;
  text-decoration: none;
  transition: background 160ms ease, border-color 160ms ease, transform 160ms ease;
}

.project-row:hover {
  border-color: var(--color-border-strong);
  background: var(--color-fill-subtle);
}

.project-row__accent {
  width: 0.5rem;
  height: 2.3rem;
  border-radius: var(--radius-pill);
}

.project-row__main {
  display: grid;
  min-width: 0;
  gap: 0.25rem;
}

.project-row__main strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.86rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.project-row__main span,
.project-row__updated {
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.project-row__arrow {
  color: var(--color-text-muted);
  font-size: 1.1rem;
}

@media (max-width: 40rem) {
  .project-row {
    grid-template-columns: auto minmax(0, 1fr) auto;
  }

  .project-row__updated {
    display: none;
  }
}
</style>

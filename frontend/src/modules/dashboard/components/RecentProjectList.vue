<script setup lang="ts">
import { computed } from 'vue'
import { useDashboardStore } from '../stores/dashboard.store'

interface Props {
  projectIds: string[]
}

const props = defineProps<Props>()
const dashboardStore = useDashboardStore()
const projects = computed(() => props.projectIds.map((id) => dashboardStore.getProjectById(id)).filter(Boolean))

const typeLabels = {
  git: 'Git 仓库',
  folder: '普通文件夹',
  blank: '探索项目',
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
        <span>{{ typeLabels[project?.type || 'folder'] }} · {{ project?.workspaceCount }} 个工作区</span>
      </span>
      <span class="project-row__updated">{{ project?.updatedAt }}</span>
      <span class="project-row__arrow" aria-hidden="true">↗</span>
    </RouterLink>
    <div v-if="!projects.length" class="project-list__empty" role="status">暂无最近项目</div>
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
  padding: 0.9rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  color: inherit;
  text-decoration: none;
  transition: background 160ms ease, border-color 160ms ease, transform 160ms ease;
}

.project-row:hover {
  transform: translateX(0.15rem);
  border-color: var(--color-border-strong);
  background: rgba(148, 163, 184, 0.08);
}

.project-row__accent {
  width: 0.5rem;
  height: 2.3rem;
  border-radius: 99px;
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

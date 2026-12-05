<script setup lang="ts">
import { projectScenarioLabels, projectTypeLabels, useProjectStore } from '../stores/project.store'
import { ElButton } from 'element-plus'

interface Props {
  projectId: string
}

const props = defineProps<Props>()
const store = useProjectStore()
const project = store.getProjectById(props.projectId)
</script>

<template>
  <article v-if="project" class="project-card">
    <div class="project-card__topline">
      <span class="project-card__accent" :style="{ background: project.accent }" aria-hidden="true"></span>
      <span class="project-card__type">{{ projectScenarioLabels[project.scenario] }} · {{ projectTypeLabels[project.type] }}</span>
      <ElButton class="project-card__more" text :aria-label="`打开${project.name}菜单`">•••</ElButton>
    </div>
    <h2>{{ project.name }}</h2>
    <p>{{ project.description }}</p>
    <div class="project-card__meta">
      <span>{{ project.workspaceCount }} 个工作区</span>
      <span>{{ project.memberCount }} 位成员</span>
      <span>{{ project.updatedAt }}</span>
    </div>
    <RouterLink class="project-card__link" :to="`/projects/${project.id}`">进入项目 <span aria-hidden="true">↗</span></RouterLink>
  </article>
</template>

<style lang="scss" scoped>
.project-card {
  display: grid;
  min-width: 0;
  padding: 1.1rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  transition: transform 160ms ease, border-color 160ms ease, box-shadow 160ms ease;
}

.project-card:hover {
  transform: translateY(-2px);
  border-color: var(--color-accent-line);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel);
}

.project-card__topline,
.project-card__meta {
  display: flex;
  align-items: center;
}

.project-card__topline {
  gap: 0.5rem;
}

.project-card__accent {
  width: 0.55rem;
  height: 0.55rem;
  border-radius: 50%;
}

.project-card__type,
.project-card__meta {
  color: var(--color-text-muted);
  font-size: 0.68rem;
}

.project-card__more {
  margin-left: auto;
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  letter-spacing: 0.12em;
}

.project-card h2 {
  margin: 1.6rem 0 0;
  color: var(--color-text-primary);
  font-size: 1.15rem;
  letter-spacing: -0.04em;
}

.project-card p {
  min-height: 2.7rem;
  margin: 0.6rem 0 1rem;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.6;
}

.project-card__meta {
  flex-wrap: wrap;
  gap: 0.55rem;
}

.project-card__meta span + span::before {
  margin-right: 0.55rem;
  content: '·';
}

.project-card__link {
  display: inline-flex;
  justify-content: space-between;
  margin-top: 1.25rem;
  padding-top: 0.85rem;
  border-top: 1px solid var(--color-border);
  color: var(--color-accent);
  font-size: 0.76rem;
  font-weight: 800;
  text-decoration: none;
}
</style>

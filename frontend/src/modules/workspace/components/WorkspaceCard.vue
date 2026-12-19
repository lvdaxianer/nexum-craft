<script setup lang="ts">
import { computed } from 'vue'
import { workspaceStatusLabels, useWorkspaceStore } from '../stores/workspace.store'
import { ElButton } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  workspaceId: string
}

const props = defineProps<Props>()
const store = useWorkspaceStore()
const workspace = computed(() => store.getWorkspaceById(props.workspaceId))
const emit = defineEmits<{ clone: [workspaceId: string]; detail: [workspaceId: string] }>()
</script>

<template>
  <article v-if="workspace" class="workspace-card">
    <div class="workspace-card__topline">
      <span class="workspace-card__status" :class="`workspace-card__status--${workspace.status}`">
        <span aria-hidden="true"></span>{{ workspaceStatusLabels[workspace.status] }}
      </span>
      <span class="workspace-card__type">{{ workspace.type === 'git' ? 'Git' : workspace.type === 'folder' ? 'Folder' : 'Blank' }}</span>
    </div>
    <h2>{{ workspace.name }}</h2>
    <p class="workspace-card__project">{{ workspace.projectName }}</p>
    <div class="workspace-card__branch"><span aria-hidden="true">⌘</span>{{ workspace.branch }}</div>
    <div class="workspace-card__tags">
      <span v-for="tag in workspace.tags" :key="tag">#{{ tag }}</span>
    </div>
    <div class="workspace-card__footer">
      <span>{{ workspace.updatedAt }}</span>
      <div>
        <ElButton data-action="clone" @click="emit('clone', workspace.id)">{{ t('ws.clone') }}</ElButton>
        <ElButton data-action="detail" @click="emit('detail', workspace.id)">{{ t('ws.detail') }}</ElButton>
        <RouterLink :to="`/projects/${workspace.projectId}/workspaces/${workspace.id}/session`">{{ t('ws.enterSession') }}</RouterLink>
        <RouterLink v-if="workspace.type === 'git'" :to="`/workspaces/${workspace.id}/session?editor=1`">{{ t('ws.openEditor') }}</RouterLink>
      </div>
    </div>
  </article>
</template>

<style lang="scss" scoped>
.workspace-card {
  display: grid;
  min-width: 0;
  padding: 1.1rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  transition: border-color 160ms ease, box-shadow 160ms ease, transform 160ms ease;
}

.workspace-card:hover {
  transform: translateY(-2px);
  border-color: var(--color-accent-line);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel);
}

.workspace-card__topline,
.workspace-card__status,
.workspace-card__footer,
.workspace-card__footer > div {
  display: flex;
  align-items: center;
}

.workspace-card__topline,
.workspace-card__footer {
  justify-content: space-between;
}

.workspace-card__status {
  gap: 0.4rem;
  color: var(--color-text-secondary);
  font-size: 0.7rem;
}

.workspace-card__status > span {
  width: 0.45rem;
  height: 0.45rem;
  border-radius: 50%;
  background: var(--color-text-muted);
}

.workspace-card__status--running > span {
  background: var(--color-accent);
  box-shadow: 0 0 0 0.25rem var(--color-accent-soft);
}

.workspace-card__status--paused > span {
  background: var(--color-warning);
}

.workspace-card__type {
  color: var(--color-text-muted);
  font-size: 0.65rem;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.workspace-card h2 {
  margin: 1.6rem 0 0;
  color: var(--color-text-primary);
  font-size: 1.15rem;
  letter-spacing: -0.04em;
}

.workspace-card__project {
  margin: 0.45rem 0 0;
  color: var(--color-text-secondary);
  font-size: 0.76rem;
}

.workspace-card__branch {
  overflow: hidden;
  margin-top: 1rem;
  padding: 0.55rem 0.65rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 0.68rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.workspace-card__branch span {
  margin-right: 0.45rem;
  color: var(--color-accent);
}

.workspace-card__tags {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35rem;
  margin-top: 0.8rem;
}

.workspace-card__tags span {
  padding: 0.25rem 0.4rem;
  border-radius: var(--radius-pill);
  background: var(--color-fill);
  color: var(--color-text-muted);
  font-size: 0.65rem;
}

.workspace-card__footer {
  gap: 0.75rem;
  margin-top: 1.1rem;
  padding-top: 0.85rem;
  border-top: 1px solid var(--color-border);
  color: var(--color-text-muted);
  font-size: 0.68rem;
}

.workspace-card__footer > div {
  gap: 0.65rem;
}

.workspace-card__footer button,
.workspace-card__footer a {
  border: 0;
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.7rem;
  text-decoration: none;
}

.workspace-card__footer button:hover,
.workspace-card__footer a:hover {
  color: var(--color-accent);
}
</style>

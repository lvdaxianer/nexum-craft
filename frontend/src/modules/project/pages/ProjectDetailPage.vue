<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute } from 'vue-router'
import { projectScenarioLabels, projectTypeLabels, useProjectStore } from '../stores/project.store'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const route = useRoute()
const projectStore = useProjectStore()
const workspaceStore = useWorkspaceStore()
const { projectState } = storeToRefs(projectStore)
const projectWorkspaceState = computed(() => workspaceStore.getProjectWorkspaceState(String(route.params.id)))
onMounted(() => {
  const projectId = String(route.params.id)
  void Promise.all([projectStore.loadProjectDetail(projectId), workspaceStore.loadWorkspacesByProject(projectId)])
})

const project = computed(() => projectStore.getProjectById(String(route.params.id)))
const projectWorkspaces = computed(() => workspaceStore.getWorkspacesByProject(String(route.params.id)))
const hasProject = computed(() => projectState.value.some((item) => item.id === route.params.id))
</script>

<template>
  <div v-if="project" class="project-detail-page">
    <RouterLink class="back-link" to="/projects">{{ t('pj.backToProject') }}</RouterLink>

    <section class="detail-hero">
      <div>
        <p class="detail-hero__eyebrow">PROJECT / SOURCE BOUNDARY</p>
        <h1>{{ project.name }}</h1>
        <p>{{ project.description }}</p>
      </div>
      <RouterLink class="primary-action" :to="`/workspaces/new?project=${project.id}`">{{ t('ws.newWorkspace') }} <span aria-hidden="true">＋</span></RouterLink>
      <RouterLink class="secondary-action" :to="`/projects/${project.id}/materials`">项目资料库 ↗</RouterLink>
    </section>

    <section class="detail-grid" :aria-label="t('pj.overviewAria')">
      <article v-if="project.templateId" class="detail-card">
        <span class="detail-card__kicker">SCENARIO TEMPLATE</span>
        <div class="metric-row"><strong>{{ project.templateName || t('pj.templateFallback') }}</strong><span>v{{ project.templateVersion }}</span></div>
        <p>{{ t('pj.templateLockedHint') }}</p>
      </article>
      <article class="detail-card detail-card--source">
        <div class="detail-card__heading">
          <span class="detail-card__kicker">SOURCE</span>
        <span class="source-badge">{{ projectScenarioLabels[project.scenario] }} · {{ projectTypeLabels[project.type] }}</span>
        </div>
        <h2>{{ project.source }}</h2>
        <p>{{ project.type === 'git' ? t('pj.gitBoundary') : t('pj.folderIsolation') }}</p>
      </article>

      <article class="detail-card">
        <span class="detail-card__kicker">PROJECT HEALTH</span>
        <div class="metric-row"><strong>{{ project.workspaceCount }}</strong><span>{{ t('pj.tabWorkspaces') }}</span></div>
        <div class="metric-row"><strong>{{ project.memberCount }}</strong><span>{{ t('pj.tabMembers') }}</span></div>
        <p>{{ t('pj.updated', { at: project.updatedAt }) }}</p>
      </article>
    </section>

    <section class="workspace-section">
      <div class="section-heading">
        <div>
          <span class="detail-card__kicker">PROJECT WORKSPACES</span>
          <h2>{{ t('pj.wsSectionTitle') }}</h2>
        </div>
        <span class="section-heading__count">{{ t('pj.itemCount', { n: projectWorkspaces.length }) }}</span>
      </div>

      <ListSkeleton v-if="projectWorkspaceState.loading && !projectWorkspaces.length" variant="row" :count="2" />
      <div v-else-if="projectWorkspaces.length" class="workspace-list">
        <RouterLink v-for="workspace in projectWorkspaces" :key="workspace.id" class="workspace-row" :to="`/projects/${project.id}/workspaces/${workspace.id}/session`">
          <span class="workspace-row__status" :class="`is-${workspace.status}`" aria-hidden="true"></span>
          <span class="workspace-row__main">
            <strong>{{ workspace.name }}</strong>
            <small>{{ workspace.path }}</small>
          </span>
          <span class="workspace-row__branch">{{ workspace.branch }}</span>
          <span class="workspace-row__arrow" aria-hidden="true">↗</span>
        </RouterLink>
      </div>
      <div v-else class="empty-state">
        <strong>{{ t('pj.wsEmpty') }}</strong>
        <span>{{ t('pj.wsEmptyDesc') }}</span>
      </div>
    </section>
  </div>

  <section v-else-if="!hasProject" class="empty-state empty-state--page">
    <span class="detail-card__kicker">PROJECT NOT FOUND</span>
    <strong>{{ t('pj.notFound') }}</strong>
    <RouterLink class="primary-action" to="/projects">{{ t('pj.backToList') }}</RouterLink>
  </section>
</template>

<style lang="scss" scoped>
.project-detail-page {
  display: grid;
  gap: 1.25rem;
}

.back-link {
  width: fit-content;
  color: var(--color-text-muted);
  font-size: 0.75rem;
  text-decoration: none;
}

.back-link:hover { color: var(--color-accent); }

.detail-hero,
.detail-card,
.workspace-section {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.detail-hero {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1.25rem;
  padding: clamp(1.25rem, 4vw, 2.25rem);
  background: linear-gradient(135deg, var(--color-accent-soft), var(--color-surface) 48%);
}

.detail-hero__eyebrow,
.detail-card__kicker {
  margin: 0;
  color: var(--color-accent);
  font-size: 0.65rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.detail-hero h1 {
  margin: 0.65rem 0 0;
  color: var(--color-text-primary);
  font-size: clamp(1.55rem, 3.5vw, 2.1rem);
  letter-spacing: -0.07em;
}

.detail-hero p:last-child {
  margin: 0.65rem 0 0;
  color: var(--color-text-secondary);
}

.primary-action {
  flex: 0 0 auto;
  padding: 0.8rem 1rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.78rem;
  font-weight: 800;
  text-decoration: none;
}

.primary-action:hover { background: var(--color-accent-soft-strong); }

.secondary-action {
  flex: 0 0 auto;
  padding: 0.8rem 1rem;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  color: var(--color-text-secondary);
  font-size: 0.78rem;
  font-weight: 800;
  text-decoration: none;
}

.secondary-action:hover { border-color: var(--color-accent-line); color: var(--color-accent); }

.detail-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(15rem, 0.8fr);
  gap: 0.85rem;
}

.detail-card { padding: 1.15rem; }

.detail-card__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.75rem;
}

.source-badge {
  padding: 0.25rem 0.5rem;
  border-radius: var(--radius-pill);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.65rem;
  font-weight: 800;
}

.detail-card h2 {
  margin: 1rem 0 0;
  overflow-wrap: anywhere;
  color: var(--color-text-primary);
  font-size: 1rem;
}

.detail-card p { color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }

.metric-row {
  display: flex;
  align-items: baseline;
  gap: 0.55rem;
  margin-top: 0.75rem;
  color: var(--color-text-secondary);
  font-size: 0.78rem;
}

.metric-row strong { color: var(--color-text-primary); font-size: 1.75rem; letter-spacing: -0.06em; }

.workspace-section { padding: 1.15rem; }

.section-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
  padding-bottom: 0.85rem;
  border-bottom: 1px solid var(--color-border);
}

.section-heading h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.1rem; }
.section-heading__count { color: var(--color-text-muted); font-size: 0.75rem; }

.workspace-list { display: grid; }

.workspace-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) minmax(8rem, 0.55fr) auto;
  align-items: center;
  gap: 0.8rem;
  padding: 1rem 0;
  border-bottom: 1px solid var(--color-fill);
  color: inherit;
  text-decoration: none;
}

.workspace-row:last-child { border-bottom: 0; }
.workspace-row:hover strong, .workspace-row:hover .workspace-row__arrow { color: var(--color-accent); }
.workspace-row__status { width: 0.55rem; height: 0.55rem; border-radius: 50%; background: var(--color-text-muted); }
.workspace-row__status.is-ready { background: var(--color-accent); }
.workspace-row__status.is-running { background: var(--color-warning); box-shadow: 0 0 0 0.2rem var(--color-warning-soft); }
.workspace-row__main { display: grid; gap: 0.25rem; min-width: 0; }
.workspace-row__main strong { color: var(--color-text-primary); font-size: 0.82rem; }
.workspace-row__main small { overflow: hidden; color: var(--color-text-muted); font-size: 0.68rem; text-overflow: ellipsis; white-space: nowrap; }
.workspace-row__branch { overflow: hidden; color: var(--color-text-secondary); font-size: 0.72rem; text-overflow: ellipsis; white-space: nowrap; }
.workspace-row__arrow { color: var(--color-text-muted); }

.empty-state { display: grid; gap: 0.35rem; padding: 2rem 1rem; color: var(--color-text-secondary); text-align: center; }
.empty-state strong { color: var(--color-text-primary); }
.empty-state--page { place-items: center; min-height: 20rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); }
.empty-state--page .primary-action { margin-top: 0.75rem; }

@media (max-width: 48rem) {
  .detail-hero { align-items: stretch; flex-direction: column; }
  .primary-action { text-align: center; }
  .detail-grid { grid-template-columns: 1fr; }
}

@media (max-width: 40rem) {
  .workspace-row { grid-template-columns: auto minmax(0, 1fr) auto; }
  .workspace-row__branch { display: none; }
}
</style>

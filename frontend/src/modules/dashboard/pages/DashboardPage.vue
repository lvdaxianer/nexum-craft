<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import DashboardStatCard from '../components/DashboardStatCard.vue'
import RecentProjectList from '../components/RecentProjectList.vue'
import ActivityTimeline from '../components/ActivityTimeline.vue'
import { useDashboardStore } from '../stores/dashboard.store'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { ElButton } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const dashboardStore = useDashboardStore()
const {
  activeTaskCount,
  activitiesError,
  activitiesState,
  hasStatsLoaded,
  isActivitiesRefreshing,
  isProjectsRefreshing,
  isRefreshing,
  isStatsRefreshing,
  projectCount,
  projectsError,
  projectsState,
  statsError,
  workspaceCount,
} = storeToRefs(dashboardStore)
const projectIds = computed(() => projectsState.value.map((project) => project.id))
const activityIds = computed(() => activitiesState.value.map((activity) => activity.id))
onMounted(() => {
  void dashboardStore.loadStats()
  void dashboardStore.loadProjects()
  void dashboardStore.loadActivities()
})
</script>

<template>
  <div class="dashboard-page">
    <section class="dashboard-hero" aria-labelledby="dashboard-title">
      <div class="dashboard-hero__title">
        <span class="dashboard-hero__bar" aria-hidden="true"></span>
        <div>
          <p class="dashboard-hero__eyebrow">MONDAY / PRIVATE INSTANCE</p>
          <h1 id="dashboard-title">{{ t('nav.dashboard') }}</h1>
          <p>{{ t('db.desc') }}</p>
        </div>
      </div>
      <RouterLink class="dashboard-hero__action" to="/projects/new">{{ t('ws.newProject') }} <span aria-hidden="true">↗</span></RouterLink>
    </section>

    <section class="dashboard-toolbar" :aria-label="t('db.toolbarAria')">
      <span>{{ t('pj.dataNote') }}</span>
      <ElButton data-testid="dashboard-refresh" link type="primary" :disabled="isRefreshing" @click="dashboardStore.loadDashboard()">
        {{ isRefreshing ? t('common.refreshing') : t('db.refreshData') }}<span v-if="isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
      </ElButton>
    </section>

    <section class="stats-section" :aria-label="t('db.overviewAria')">
      <ListSkeleton v-if="isStatsRefreshing && !hasStatsLoaded" data-testid="dashboard-stats-skeleton" variant="row" :count="3" />
      <div v-else class="stats-grid">
        <DashboardStatCard :label="t('pj.listTitle')" :value="String(projectCount)" :hint="t('db.statProjectsHint')" tone="accent" />
        <DashboardStatCard :label="t('ws.listTitle')" :value="String(workspaceCount)" :hint="t('db.statWorkspacesHint')" tone="cool" />
        <DashboardStatCard :label="t('db.statTasks')" :value="String(activeTaskCount)" :hint="t('db.statTasksHint')" tone="neutral" />
      </div>
      <p v-if="statsError" class="dashboard-error" role="alert" data-testid="dashboard-stats-error">
        {{ statsError }}
        <ElButton link type="primary" :disabled="isStatsRefreshing" @click="dashboardStore.loadStats()">{{ t('common.retry') }}</ElButton>
      </p>
    </section>

    <div class="dashboard-grid">
      <section class="dashboard-panel dashboard-panel--projects" aria-labelledby="projects-title">
        <div class="dashboard-panel__heading">
          <div>
            <p class="dashboard-panel__eyebrow">PROJECTS</p>
            <h2 id="projects-title">{{ t('db.recentProjects') }}</h2>
          </div>
          <RouterLink to="/projects">{{ t('db.viewAll') }}</RouterLink>
        </div>
        <div class="dashboard-panel__body">
          <p v-if="projectsError" class="dashboard-error" role="alert" data-testid="dashboard-project-error">
            {{ projectsError }}
            <ElButton link type="primary" :disabled="isProjectsRefreshing" @click="dashboardStore.loadProjects()">{{ t('common.retry') }}</ElButton>
          </p>
          <ListSkeleton v-if="isProjectsRefreshing && !projectsState.length" data-testid="dashboard-projects-skeleton" variant="row" :count="3" />
          <RecentProjectList v-else :project-ids="projectIds" />
        </div>
      </section>

      <section class="dashboard-panel" aria-labelledby="activity-title">
        <div class="dashboard-panel__heading">
          <div>
            <p class="dashboard-panel__eyebrow">ACTIVITY</p>
            <h2 id="activity-title">{{ t('db.recentActivity') }}</h2>
          </div>
          <RouterLink to="/audit">{{ t('au.pageTitle') }}</RouterLink>
        </div>
        <div class="dashboard-panel__body dashboard-panel__body--timeline">
          <p v-if="activitiesError" class="dashboard-error" role="alert" data-testid="dashboard-activity-error">
            {{ activitiesError }}
            <ElButton link type="primary" :disabled="isActivitiesRefreshing" @click="dashboardStore.loadActivities()">{{ t('common.retry') }}</ElButton>
          </p>
          <ListSkeleton v-if="isActivitiesRefreshing && !activitiesState.length" data-testid="dashboard-activities-skeleton" variant="row" :count="3" />
          <ActivityTimeline v-else :activity-ids="activityIds" />
        </div>
      </section>
    </div>

    <section class="quick-start" aria-labelledby="quick-start-title">
      <div>
        <p class="dashboard-panel__eyebrow">START SMALL, SHIP OFTEN</p>
        <h2 id="quick-start-title">{{ t('db.quickStartTitle') }}</h2>
        <p>{{ t('db.quickStartDesc') }}</p>
      </div>
      <RouterLink v-if="projectsState.length" class="quick-start__link" to="/workspaces/new">{{ t('db.createWorkspace') }} <span aria-hidden="true">→</span></RouterLink>
      <RouterLink v-else class="quick-start__link" to="/projects/new">{{ t('ws.newProject') }} <span aria-hidden="true">→</span></RouterLink>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.dashboard-page {
  display: grid;
  gap: clamp(1rem, 2.5vw, 1.3rem);
}

.dashboard-hero {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
  padding: clamp(0.25rem, 1vw, 0.75rem) 0;
}

.dashboard-hero__title {
  display: flex;
  gap: 1.1rem;
}

.dashboard-hero__bar {
  width: 4px;
  border-radius: var(--radius-pill);
  background: var(--color-accent);
}

.dashboard-hero__eyebrow,
.dashboard-panel__eyebrow {
  margin: 0 0 0.6rem;
  color: var(--color-accent);
  font-size: 0.66rem;
  font-weight: 800;
  letter-spacing: 0.18em;
}

.dashboard-hero h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.6rem, 3.5vw, 2rem);
  letter-spacing: -0.05em;
  line-height: 1.05;
}

.dashboard-hero p:last-child {
  margin: 0.7rem 0 0;
  color: var(--color-text-secondary);
  font-size: clamp(0.88rem, 2vw, 0.95rem);
}

.dashboard-hero__action,
.quick-start__link {
  display: inline-flex;
  align-items: center;
  gap: 0.55rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-size: 0.93rem;
  font-weight: 600;
  text-decoration: none;
  transition: background 160ms ease;
}

.dashboard-hero__action {
  padding: 0.7rem 1.05rem;
}

.dashboard-hero__action:hover,
.quick-start__link:hover {
  background: var(--color-accent-strong);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1rem;
}

.dashboard-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.75rem 1.1rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.dashboard-toolbar button,
.dashboard-error button {
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.72rem;
  font-weight: 800;
}

.dashboard-toolbar button:disabled,
.dashboard-error button:disabled {
  cursor: wait;
  opacity: 0.55;
}

.dashboard-error {
  margin: 0;
  padding: 0.7rem 0.8rem;
  border: 1px solid color-mix(in srgb, var(--color-danger) 30%, transparent);
  border-radius: var(--radius-sm);
  background: color-mix(in srgb, var(--color-danger) 9%, transparent);
  color: var(--color-danger);
  font-size: 0.72rem;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(18rem, 0.9fr);
  gap: 1rem;
}

.dashboard-panel,
.quick-start {
  min-width: 0;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel), var(--highlight-panel);
}

.dashboard-panel__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.8rem 1.15rem;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface-inset);
}

.dashboard-panel__body {
  padding: 0.6rem 0.7rem;
}

.dashboard-panel__body--timeline {
  padding: 1.1rem 1.4rem 1.2rem;
}

.dashboard-panel__heading h2,
.quick-start h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.05rem;
  letter-spacing: -0.02em;
}

.dashboard-panel__heading .dashboard-panel__eyebrow {
  margin-bottom: 0.35rem;
  font-size: 0.6rem;
  letter-spacing: 0.16em;
}

.dashboard-panel__heading a {
  color: var(--color-text-secondary);
  font-size: 0.72rem;
  text-decoration: none;
}

.dashboard-panel__heading a:hover {
  color: var(--color-accent);
}

.quick-start {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1.25rem;
  padding: 1.05rem 1.2rem;
  border-color: var(--color-border);
  background: var(--color-surface);
}

.quick-start p:last-child {
  margin: 0.5rem 0 0;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
}

.quick-start__link {
  flex: 0 0 auto;
  padding: 0.8rem 1.1rem;
}

@media (max-width: 56rem) {
  .dashboard-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 40rem) {
  .dashboard-hero,
  .quick-start {
    align-items: stretch;
    flex-direction: column;
  }

  .dashboard-hero__action,
  .quick-start__link {
    justify-content: center;
  }

  .stats-grid {
    grid-template-columns: 1fr;
  }

  .dashboard-toolbar {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>

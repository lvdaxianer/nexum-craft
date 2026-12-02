<script setup lang="ts">
import { storeToRefs } from 'pinia'
import DashboardStatCard from '../components/DashboardStatCard.vue'
import RecentProjectList from '../components/RecentProjectList.vue'
import ActivityTimeline from '../components/ActivityTimeline.vue'
import { useDashboardStore } from '../stores/dashboard.store'

const dashboardStore = useDashboardStore()
const { projectCount, workspaceCount } = storeToRefs(dashboardStore)
const projectIds = dashboardStore.projectsState.map((project) => project.id)
const activityIds = dashboardStore.activitiesState.map((activity) => activity.id)
</script>

<template>
  <div class="dashboard-page">
    <section class="dashboard-hero" aria-labelledby="dashboard-title">
      <div>
        <p class="dashboard-hero__eyebrow">MONDAY / PRIVATE INSTANCE</p>
        <h1 id="dashboard-title">工作台</h1>
        <p>从一个工作区开始，把想法变成可以运行的代码。</p>
      </div>
      <RouterLink class="dashboard-hero__action" to="/projects/new">新建项目 <span aria-hidden="true">↗</span></RouterLink>
    </section>

    <section class="stats-grid" aria-label="平台概览">
      <DashboardStatCard label="项目" :value="String(projectCount)" hint="当前可访问的项目" tone="accent" />
      <DashboardStatCard label="工作区" :value="String(workspaceCount)" hint="分布在全部项目中" tone="blue" />
      <DashboardStatCard label="运行中的任务" value="2" hint="Agent 正在处理需求" tone="pink" />
    </section>

    <div class="dashboard-grid">
      <section class="dashboard-panel dashboard-panel--projects" aria-labelledby="projects-title">
        <div class="dashboard-panel__heading">
          <div>
            <p class="dashboard-panel__eyebrow">PROJECTS</p>
            <h2 id="projects-title">最近项目</h2>
          </div>
          <RouterLink to="/projects">查看全部</RouterLink>
        </div>
        <RecentProjectList :project-ids="projectIds" />
      </section>

      <section class="dashboard-panel" aria-labelledby="activity-title">
        <div class="dashboard-panel__heading">
          <div>
            <p class="dashboard-panel__eyebrow">ACTIVITY</p>
            <h2 id="activity-title">最近动态</h2>
          </div>
          <RouterLink to="/audit">审计记录</RouterLink>
        </div>
        <ActivityTimeline :activity-ids="activityIds" />
      </section>
    </div>

    <section class="quick-start" aria-labelledby="quick-start-title">
      <div>
        <p class="dashboard-panel__eyebrow">START SMALL, SHIP OFTEN</p>
        <h2 id="quick-start-title">准备好开始探索了吗？</h2>
        <p>创建一个独立工作区，让 Agent 在安全的路径里陪你完成下一步。</p>
      </div>
      <RouterLink class="quick-start__link" to="/workspaces/new">创建工作区 <span aria-hidden="true">→</span></RouterLink>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.dashboard-page {
  display: grid;
  gap: clamp(1.25rem, 3vw, 2rem);
}

.dashboard-hero {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
  padding: clamp(0.25rem, 1vw, 0.75rem) 0;
}

.dashboard-hero__eyebrow,
.dashboard-panel__eyebrow {
  margin: 0 0 0.65rem;
  color: var(--color-accent);
  font-size: 0.68rem;
  font-weight: 800;
  letter-spacing: 0.13em;
}

.dashboard-hero h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(2rem, 5vw, 3.6rem);
  letter-spacing: -0.07em;
}

.dashboard-hero p:last-child {
  margin: 0.75rem 0 0;
  color: var(--color-text-secondary);
  font-size: clamp(0.88rem, 2vw, 1rem);
}

.dashboard-hero__action,
.quick-start__link {
  display: inline-flex;
  align-items: center;
  gap: 0.65rem;
  border: 1px solid rgba(110, 231, 183, 0.32);
  border-radius: var(--radius-md);
  background: rgba(110, 231, 183, 0.1);
  color: var(--color-accent);
  font-size: 0.82rem;
  font-weight: 800;
  text-decoration: none;
}

.dashboard-hero__action {
  padding: 0.8rem 1rem;
}

.dashboard-hero__action:hover,
.quick-start__link:hover {
  background: rgba(110, 231, 183, 0.16);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 0.85rem;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.35fr) minmax(18rem, 0.9fr);
  gap: 0.85rem;
}

.dashboard-panel,
.quick-start {
  min-width: 0;
  padding: clamp(1rem, 2.5vw, 1.35rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: rgba(17, 24, 39, 0.72);
}

.dashboard-panel__heading {
  display: flex;
  align-items: start;
  justify-content: space-between;
  gap: 1rem;
  margin-bottom: 1rem;
}

.dashboard-panel__heading h2,
.quick-start h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.05rem;
  letter-spacing: -0.03em;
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
  background:
    linear-gradient(110deg, rgba(110, 231, 183, 0.1), transparent 48%),
    rgba(17, 24, 39, 0.72);
}

.quick-start p:last-child {
  margin: 0.5rem 0 0;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
}

.quick-start__link {
  flex: 0 0 auto;
  padding: 0.75rem 0.9rem;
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
}
</style>

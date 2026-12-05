<script setup lang="ts">
import { onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ProjectCard from '../components/ProjectCard.vue'
import { useProjectStore } from '../stores/project.store'
import { ElButton } from 'element-plus'

const store = useProjectStore()
const { projectState } = storeToRefs(store)
onMounted(() => { void store.loadProjects() })
</script>

<template>
  <div class="project-list-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">PROJECTS / SOURCE BOUNDARIES</p>
        <h1>项目</h1>
        <p>每个项目可以绑定 Git，也可以作为普通文件夹或空白探索空间。</p>
      </div>
      <RouterLink class="page-heading__action" to="/projects/new">新建项目 <span aria-hidden="true">＋</span></RouterLink>
    </section>

    <section class="project-toolbar" aria-label="项目筛选">
      <span>全部项目 <strong>{{ projectState.length }}</strong></span>
      <span class="project-toolbar__note">数据来自当前私有化平台实例</span>
      <ElButton :disabled="store.isRefreshing" @click="store.loadProjects()">{{ store.isRefreshing ? '刷新中…' : '刷新' }}<span v-if="store.isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span></ElButton>
    </section>

    <p v-if="store.errorMessage" class="inline-error" role="alert">{{ store.errorMessage }} <ElButton link type="primary" @click="store.loadProjects()">重试</ElButton></p>

    <ListSkeleton v-if="store.isRefreshing && !projectState.length" variant="card" />
    <section v-else-if="projectState.length" class="project-grid" aria-label="项目列表">
      <ProjectCard v-for="project in projectState" :key="project.id" :project-id="project.id" />
    </section>
    <ListEmpty v-else-if="!store.errorMessage" title="暂无项目" description="项目是工作区的归属单位，先创建一个项目，再为它添加独立的工作区。">
      <RouterLink to="/projects/new">新建项目 <span aria-hidden="true">＋</span></RouterLink>
    </ListEmpty>
  </div>
</template>

<style lang="scss" scoped>
.project-list-page {
  display: grid;
  gap: 1.25rem;
}

.page-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
}

.page-heading__eyebrow {
  margin: 0 0 0.6rem;
  color: var(--color-accent);
  font-size: 0.67rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.page-heading h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.55rem, 3.5vw, 2.1rem);
  letter-spacing: -0.07em;
}

.page-heading p:last-child {
  margin: 0.7rem 0 0;
  color: var(--color-text-secondary);
  line-height: 1.6;
}

.page-heading__action {
  padding: 0.8rem 1rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.78rem;
  font-weight: 800;
  text-decoration: none;
}

.page-heading__action:hover {
  background: var(--color-accent-soft-strong);
}

.project-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 0.8rem;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-secondary);
  font-size: 0.78rem;
}

.project-toolbar strong {
  color: var(--color-accent);
}

.project-toolbar__note {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.project-toolbar button,
.inline-error button {
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.7rem;
  font-weight: 800;
}

.project-toolbar button:disabled { cursor: wait; opacity: 0.55; }

.inline-error {
  margin: 0;
  padding: 0.7rem 0.8rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.72rem;
}

.project-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(15rem, 18rem));
  gap: 0.75rem;
}

@media (max-width: 40rem) {
  .page-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .page-heading__action {
    text-align: center;
  }

  .project-toolbar__note {
    display: none;
  }

  .project-grid {
    grid-template-columns: 1fr;
  }
}
</style>

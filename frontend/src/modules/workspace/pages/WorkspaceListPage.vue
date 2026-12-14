<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import { storeToRefs } from 'pinia'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import WorkspaceCard from '../components/WorkspaceCard.vue'
import WorkspaceDrawer from '../components/WorkspaceDrawer.vue'
import WorkspaceCloneDialog from '../components/WorkspaceCloneDialog.vue'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { useWorkspaceStore } from '../stores/workspace.store'
import { useWorkspaceClone } from '../useWorkspaceClone'
import { ElButton } from 'element-plus'

const store = useWorkspaceStore()
const router = useRouter()
const projectStore = useProjectStore()
const { workspaceState } = storeToRefs(store)
const { projectState } = storeToRefs(projectStore)
const detailWorkspaceId = shallowRef<string | null>(null)
const cloneFlow = useWorkspaceClone()
const { branches: cloneBranches, branchesLoading: cloneBranchesLoading, branchError: cloneBranchError, cloneError, confirm: confirmCloneRequest, currentBranch: cloneCurrentBranch, dialogProjectType, isCloning, open: openCloneRequest, close: closeCloneRequest, retryBranches: retryCloneBranchesRequest, source: cloneSource } = cloneFlow

interface WorkspaceProjectGroup {
  projectId: string
  projectName: string
  workspaces: typeof workspaceState.value
}

const projectGroups = computed<WorkspaceProjectGroup[]>(() => {
  const groups: WorkspaceProjectGroup[] = []
  for (const workspace of workspaceState.value.filter((item) => !item.archived)) {
    let group = groups.find((item) => item.projectId === workspace.projectId)
    if (!group) {
      group = { projectId: workspace.projectId, projectName: workspace.projectName, workspaces: [] }
      groups.push(group)
    }
    group.workspaces.push(workspace)
  }
  return groups
})

const hasProjects = computed(() => projectState.value.length > 0)

onMounted(() => {
  void store.loadWorkspaces()
  void projectStore.loadProjects()
})

function openClone(id: string): void { void openCloneRequest(id) }

function closeClone(): void { closeCloneRequest() }

function retryCloneBranches(): void { void retryCloneBranchesRequest() }

async function confirmClone(payload: { name: string; branch?: string }) {
  try {
    const clone = await confirmCloneRequest(payload)
    if (clone) await router.push(`/workspaces/${clone.id}/session`)
  } catch {
    // 克隆错误由共享流程保留在当前表单状态中。
  }
}
</script>

<template>
  <div class="workspace-list-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">WORKSPACES / ISOLATED ENVIRONMENTS</p>
        <h1>工作区</h1>
        <p>工作区归属于项目，每个工作区都是独立的代码、分支、资源和 Agent 执行环境。</p>
      </div>
      <RouterLink v-if="hasProjects" class="page-heading__action" to="/workspaces/new">新建工作区 <span aria-hidden="true">＋</span></RouterLink>
      <RouterLink v-else class="page-heading__action" to="/projects/new">新建项目 <span aria-hidden="true">＋</span></RouterLink>
    </section>

    <section class="workspace-toolbar" aria-label="工作区筛选">
      <span>全部工作区 <strong>{{ workspaceState.length }}</strong> · 分布在 <strong>{{ projectGroups.length }}</strong> 个项目</span>
      <span class="workspace-toolbar__note">物理路径隔离 / 项目级权限</span>
      <ElButton :disabled="store.isRefreshing" @click="store.loadWorkspaces()">{{ store.isRefreshing ? '刷新中…' : '刷新' }}<span v-if="store.isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span></ElButton>
    </section>

    <p v-if="store.errorMessage" class="inline-error" role="alert">{{ store.errorMessage }} <ElButton link type="primary" @click="store.loadWorkspaces()">重试</ElButton></p>

    <ListSkeleton v-if="store.isRefreshing && !workspaceState.length" variant="card" />
    <ListEmpty v-else-if="!workspaceState.length && !store.errorMessage" :title="hasProjects ? '暂无工作区' : '还没有项目'" :description="hasProjects ? '工作区归属于项目，是独立的代码、分支和 Agent 执行环境。' : '工作区必须归属于项目，先创建一个项目，再为它添加独立的工作区。'">
      <RouterLink v-if="hasProjects" to="/workspaces/new">新建工作区 <span aria-hidden="true">＋</span></RouterLink>
      <RouterLink v-else to="/projects/new">新建项目 <span aria-hidden="true">＋</span></RouterLink>
    </ListEmpty>
    <template v-else>
      <section v-for="group in projectGroups" :key="group.projectId" class="workspace-group" :aria-label="`${group.projectName} 的工作区`">
      <header class="workspace-group__heading">
        <div>
          <span class="workspace-group__kicker">PROJECT</span>
          <h2>{{ group.projectName }}</h2>
        </div>
        <span class="workspace-group__meta">
          <span>{{ group.workspaces.length }} 个工作区</span>
          <RouterLink class="workspace-group__link" :to="`/projects/${group.projectId}`">项目详情 ↗</RouterLink>
        </span>
      </header>
      <div class="workspace-grid">
        <WorkspaceCard v-for="workspace in group.workspaces" :key="workspace.id" :workspace-id="workspace.id" @clone="openClone" @detail="detailWorkspaceId = $event" />
      </div>
    </section>
    </template>

    <WorkspaceDrawer
      v-if="detailWorkspaceId"
      :workspace-id="detailWorkspaceId"
      @close="detailWorkspaceId = null"
      @deleted="detailWorkspaceId = null"
    />

    <WorkspaceCloneDialog
      :open="Boolean(cloneSource)"
      :workspace-name="cloneSource?.name || ''"
      :project-type="dialogProjectType"
      :current-branch="cloneCurrentBranch"
      :branches="cloneBranches"
      :branches-loading="cloneBranchesLoading"
      :branch-error="cloneBranchError"
      :error="cloneError"
      :submitting="isCloning"
      @close="closeClone"
      @retry-branches="retryCloneBranches"
      @confirm="confirmClone"
    />
  </div>
</template>

<style lang="scss" scoped>
.workspace-list-page {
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

.workspace-toolbar {
  display: flex;
  justify-content: space-between;
  padding-bottom: 0.8rem;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-secondary);
  font-size: 0.78rem;
}

.workspace-toolbar strong {
  color: var(--color-accent);
}

.workspace-toolbar__note {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.workspace-toolbar button,
.inline-error button {
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.7rem;
  font-weight: 800;
}

.workspace-toolbar button:disabled { cursor: wait; opacity: 0.55; }

.inline-error { margin: 0; padding: 0.7rem 0.8rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.72rem; }

.workspace-group {
  display: grid;
  gap: 0.75rem;
}

.workspace-group__heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
  padding: 0 0.15rem;
}

.workspace-group__kicker {
  color: var(--color-text-muted);
  font-size: 0.6rem;
  font-weight: 800;
  letter-spacing: 0.16em;
}

.workspace-group__heading h2 {
  margin: 0.3rem 0 0;
  color: var(--color-text-primary);
  font-size: 1rem;
  letter-spacing: -0.02em;
}

.workspace-group__meta {
  display: flex;
  align-items: center;
  gap: 0.9rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.workspace-group__link {
  color: var(--color-accent);
  font-weight: 700;
  text-decoration: none;
}

.workspace-group__link:hover {
  text-decoration: underline;
}

.workspace-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(16rem, 19rem));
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

  .workspace-toolbar__note {
    display: none;
  }

  .workspace-grid {
    grid-template-columns: 1fr;
  }
}
</style>

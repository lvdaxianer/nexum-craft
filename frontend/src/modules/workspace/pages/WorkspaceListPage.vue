<script setup lang="ts">
import { computed, onMounted, shallowRef } from 'vue'
import { storeToRefs } from 'pinia'
import WorkspaceCard from '../components/WorkspaceCard.vue'
import WorkspaceCloneDialog from '../components/WorkspaceCloneDialog.vue'
import { useWorkspaceStore } from '../stores/workspace.store'
import { ElButton } from 'element-plus'

const store = useWorkspaceStore()
const { workspaceState } = storeToRefs(store)
const cloneSourceId = shallowRef<string | null>(null)
const isCloning = shallowRef(false)
const cloneSource = computed(() => (cloneSourceId.value ? store.getWorkspaceById(cloneSourceId.value) : undefined))
onMounted(() => { void store.loadWorkspaces() })

function openClone(id: string) {
  cloneSourceId.value = id
}

function closeClone() {
  if (!isCloning.value) cloneSourceId.value = null
}

async function confirmClone(name: string) {
  if (!cloneSourceId.value) return
  isCloning.value = true
  try {
    await store.cloneWorkspace(cloneSourceId.value, name)
    cloneSourceId.value = null
  } finally {
    isCloning.value = false
  }
}
</script>

<template>
  <div class="workspace-list-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">WORKSPACES / ISOLATED ENVIRONMENTS</p>
        <h1>工作区</h1>
        <p>每个工作区都是独立的代码、分支、资源和 Agent 执行环境。</p>
      </div>
      <RouterLink class="page-heading__action" to="/workspaces/new">新建工作区 <span aria-hidden="true">＋</span></RouterLink>
    </section>

    <section class="workspace-toolbar" aria-label="工作区筛选">
      <span>全部工作区 <strong>{{ workspaceState.length }}</strong></span>
      <span class="workspace-toolbar__note">物理路径隔离 / 项目级权限</span>
      <ElButton :disabled="store.isRefreshing" @click="store.loadWorkspaces()">{{ store.isRefreshing ? '刷新中…' : '刷新' }}<span v-if="store.isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span></ElButton>
    </section>

    <p v-if="store.errorMessage" class="inline-error" role="alert">{{ store.errorMessage }} <ElButton link type="primary" @click="store.loadWorkspaces()">重试</ElButton></p>

    <section class="workspace-grid" aria-label="工作区列表">
      <WorkspaceCard v-for="workspace in workspaceState" :key="workspace.id" :workspace-id="workspace.id" @clone="openClone" />
    </section>

    <WorkspaceCloneDialog
      :open="Boolean(cloneSource)"
      :workspace-name="cloneSource?.name || ''"
      :submitting="isCloning"
      @close="closeClone"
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

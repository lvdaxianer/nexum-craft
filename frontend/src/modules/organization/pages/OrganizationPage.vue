<script setup lang="ts">
import { onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import DepartmentTree from '../components/DepartmentTree.vue'
import UserTable from '../components/UserTable.vue'
import RolePermissionPanel from '../components/RolePermissionPanel.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { errorMessage, isPermissionDenied, isRefreshing, isUsersRefreshing } = storeToRefs(store)
onMounted(() => { void store.loadOrganization() })
</script>

<template>
  <div class="organization-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">ORGANIZATION / GOVERNANCE</p>
        <h1>组织管理</h1>
        <p>管理多级部门、人员目录和平台角色，让每个项目的边界清晰可见。</p>
      </div>
      <button class="page-heading__action" type="button">添加用户 <span aria-hidden="true">＋</span></button>
    </section>

    <section class="organization-toolbar" aria-label="组织数据操作">
      <span>目录、角色和权限均受当前组织作用域控制</span>
      <button data-testid="organization-refresh" type="button" :disabled="isRefreshing || isUsersRefreshing" @click="store.loadOrganization()">
        {{ isRefreshing || isUsersRefreshing ? '刷新中…' : '刷新目录' }}
      </button>
    </section>

    <p v-if="errorMessage && !isPermissionDenied" class="organization-error" role="alert">
      {{ errorMessage }}
      <button data-testid="organization-retry" type="button" :disabled="isRefreshing" @click="store.loadOrganization()">重试</button>
    </p>

    <div v-if="isPermissionDenied" data-testid="organization-permission" class="permission-state" role="alert">
      <strong>暂无组织目录权限</strong>
      <span>{{ errorMessage }}</span>
      <button data-testid="organization-retry" type="button" :disabled="isRefreshing" @click="store.loadOrganization()">重新检查权限</button>
    </div>

    <div class="organization-grid">
      <section class="surface-panel department-panel" aria-labelledby="department-title">
        <div class="surface-panel__heading">
          <div>
            <p class="surface-panel__eyebrow">DEPARTMENTS</p>
            <h2 id="department-title">部门架构</h2>
          </div>
          <button type="button" class="text-action">新建部门</button>
        </div>
        <DepartmentTree />
      </section>

      <section class="surface-panel user-panel" aria-labelledby="user-title">
        <div class="surface-panel__heading">
          <div>
            <p class="surface-panel__eyebrow">PEOPLE DIRECTORY</p>
            <h2 id="user-title">人员目录</h2>
          </div>
          <button type="button" class="text-action">筛选</button>
        </div>
        <UserTable v-if="!isPermissionDenied" />
        <div v-else class="permission-state permission-state--panel" role="status">
          <span>人员目录暂不可见，请联系平台管理员。</span>
        </div>
      </section>
    </div>

    <section class="surface-panel" aria-labelledby="role-title">
      <div class="surface-panel__heading">
        <div>
          <p class="surface-panel__eyebrow">ROLE & PERMISSION</p>
          <h2 id="role-title">角色与权限</h2>
        </div>
        <button type="button" class="text-action">管理权限</button>
      </div>
      <RolePermissionPanel />
    </section>
  </div>
</template>

<style lang="scss" scoped>
.organization-page {
  display: grid;
  gap: 1.25rem;
}

.organization-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding-bottom: 0.8rem;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.organization-toolbar button,
.organization-error button,
.permission-state button {
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.7rem;
  font-weight: 800;
}

.organization-toolbar button:disabled,
.organization-error button:disabled,
.permission-state button:disabled {
  cursor: wait;
  opacity: 0.55;
}

.organization-error,
.permission-state {
  display: grid;
  gap: 0.45rem;
  margin: 0;
  padding: 0.8rem;
  border: 1px solid rgba(251, 113, 133, 0.28);
  border-radius: var(--radius-sm);
  background: rgba(251, 113, 133, 0.08);
  color: var(--color-danger);
  font-size: 0.72rem;
}

.permission-state strong {
  color: var(--color-text-primary);
}

.permission-state--panel {
  min-height: 8rem;
  place-content: center;
  border-color: var(--color-border);
  background: rgba(148, 163, 184, 0.05);
  color: var(--color-text-muted);
  text-align: center;
}

.page-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
}

.page-heading__eyebrow,
.surface-panel__eyebrow {
  margin: 0 0 0.6rem;
  color: var(--color-accent);
  font-size: 0.67rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.page-heading h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(2rem, 5vw, 3.25rem);
  letter-spacing: -0.07em;
}

.page-heading p:last-child {
  max-width: 40rem;
  margin: 0.7rem 0 0;
  color: var(--color-text-secondary);
  line-height: 1.6;
}

.page-heading__action,
.text-action {
  border: 1px solid rgba(110, 231, 183, 0.3);
  border-radius: var(--radius-md);
  background: rgba(110, 231, 183, 0.08);
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.76rem;
  font-weight: 800;
}

.page-heading__action {
  min-height: 2.6rem;
  padding: 0 0.9rem;
}

.text-action {
  padding: 0.45rem 0.6rem;
  border-color: transparent;
  background: transparent;
}

.page-heading__action:hover,
.text-action:hover {
  background: rgba(110, 231, 183, 0.14);
}

.organization-grid {
  display: grid;
  grid-template-columns: minmax(15rem, 0.75fr) minmax(0, 1.8fr);
  gap: 1rem;
}

.surface-panel {
  min-width: 0;
  padding: clamp(1rem, 2.5vw, 1.35rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: rgba(17, 24, 39, 0.72);
}

.surface-panel__heading {
  display: flex;
  align-items: start;
  justify-content: space-between;
  gap: 1rem;
  margin-bottom: 1rem;
}

.surface-panel__heading h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1rem;
  letter-spacing: -0.03em;
}

@media (max-width: 56rem) {
  .organization-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 40rem) {
  .page-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .page-heading__action {
    width: 100%;
  }

  .organization-toolbar {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>

<script setup lang="ts">
import { onMounted } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton } from 'element-plus'
import UserTable from '../components/UserTable.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { errorMessage, isPermissionDenied, isRefreshing, isUsersRefreshing } = storeToRefs(store)
onMounted(() => { void store.loadOrganization() })
</script>

<template>
  <div class="organization-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">ORGANIZATION / PEOPLE</p>
        <h1>人员管理</h1>
        <p>管理平台成员目录、部门归属与账号状态。</p>
      </div>
      <ElButton class="page-heading__action">添加用户 <span aria-hidden="true">＋</span></ElButton>
    </section>

    <section class="organization-toolbar" aria-label="人员数据操作">
      <span>人员目录受当前组织作用域控制</span>
      <ElButton data-testid="organization-refresh" link type="primary" :disabled="isRefreshing || isUsersRefreshing" @click="store.loadOrganization()">
        {{ isRefreshing || isUsersRefreshing ? '刷新中…' : '刷新目录' }}<span v-if="isRefreshing || isUsersRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
      </ElButton>
    </section>

    <p v-if="errorMessage && !isPermissionDenied" class="organization-error" role="alert">
      {{ errorMessage }}
      <ElButton data-testid="organization-retry" link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">重试</ElButton>
    </p>

    <div v-if="isPermissionDenied" data-testid="organization-permission" class="permission-state" role="alert">
      <strong>暂无组织目录权限</strong>
      <span>{{ errorMessage }}</span>
      <ElButton data-testid="organization-retry" link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">重新检查权限</ElButton>
    </div>

    <section class="surface-panel" aria-labelledby="user-title">
      <div class="surface-panel__heading">
        <div>
          <p class="surface-panel__eyebrow">PEOPLE DIRECTORY</p>
          <h2 id="user-title">人员目录</h2>
        </div>
        <ElButton class="text-action">筛选</ElButton>
      </div>
      <UserTable v-if="!isPermissionDenied" />
      <div v-else class="permission-state permission-state--panel" role="status">
        <span>人员目录暂不可见，请联系平台管理员。</span>
      </div>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.organization-page {
  display: grid;
  gap: 1.25rem;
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
  font-size: clamp(1.55rem, 3.5vw, 2.1rem);
  letter-spacing: -0.07em;
}

.page-heading p:last-child {
  max-width: 40rem;
  margin: 0.7rem 0 0;
  color: var(--color-text-secondary);
  line-height: 1.6;
}

.page-heading__action {
  min-height: 2.6rem;
  padding: 0 0.9rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.76rem;
  font-weight: 800;
}

.page-heading__action:hover {
  background: var(--color-accent-soft-strong);
  color: var(--color-accent);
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

.organization-error,
.permission-state {
  display: grid;
  gap: 0.45rem;
  margin: 0;
  padding: 0.8rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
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
  background: var(--color-fill-subtle);
  color: var(--color-text-muted);
  text-align: center;
}

.surface-panel {
  min-width: 0;
  padding: clamp(0.85rem, 2vw, 1.1rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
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

.text-action {
  padding: 0.45rem 0.6rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-accent);
  font-size: 0.76rem;
  font-weight: 800;
}

.text-action:hover {
  background: var(--color-accent-soft-strong);
}

@media (max-width: 40rem) {
  .page-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .organization-toolbar {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>

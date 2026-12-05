<script setup lang="ts">
import { storeToRefs } from 'pinia'
import { ElPagination } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { activeDepartment, activeUsers, isRefreshing, isUsersRefreshing, userPage } = storeToRefs(store)
</script>

<template>
  <div class="user-table">
    <div class="user-table__summary">
      <span>{{ activeDepartment?.name || '全部部门' }}</span>
      <span>{{ activeUsers.length }} 位成员</span>
    </div>
    <ListSkeleton v-if="isUsersRefreshing && !activeUsers.length" variant="row" :count="5" />
    <div v-else-if="activeUsers.length" class="user-table__list" role="table" aria-label="人员目录">
      <div v-for="user in activeUsers" :key="user.id" class="user-row" role="row">
        <span class="user-row__avatar" aria-hidden="true">{{ user.name.slice(0, 1) }}</span>
        <span class="user-row__name">
          <strong>{{ user.name }}</strong>
          <small>{{ user.username }}</small>
        </span>
        <span class="user-row__role">{{ user.roleName }}</span>
        <span class="user-row__status" :class="`user-row__status--${user.status}`">
          {{ user.status === 'active' ? '正常' : '已禁用' }}
        </span>
        <span class="user-row__time">{{ user.lastActive }}</span>
      </div>
    </div>
    <div v-else class="empty-state" role="status">
      <strong>当前部门暂无成员</strong>
      <span>可以切换部门或联系管理员添加成员。</span>
    </div>
    <ElPagination
      v-if="userPage.totalPages > 1"
      class="user-pagination"
      background
      layout="prev, pager, next"
      :current-page="userPage.page"
      :page-size="userPage.pageSize"
      :total="userPage.total"
      :disabled="isRefreshing || isUsersRefreshing"
      @current-change="store.loadUsers"
    />
  </div>
</template>

<style lang="scss" scoped>
.user-table {
  display: grid;
  gap: 0.8rem;
}

.user-table__summary {
  display: flex;
  justify-content: space-between;
  color: var(--color-text-secondary);
  font-size: 0.75rem;
}

.user-table__list {
  display: grid;
  gap: 0.35rem;
}

.empty-state {
  display: grid;
  place-items: center;
  gap: 0.4rem;
  min-height: 8rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-align: center;
}

.empty-state strong {
  color: var(--color-text-primary);
}

.user-pagination {
  justify-content: end;
  margin-top: 0.2rem;
}

.user-pagination :deep(.el-pager li),
.user-pagination :deep(.btn-prev),
.user-pagination :deep(.btn-next) {
  background: var(--color-surface-inset);
  color: var(--color-text-secondary);
}

.user-pagination :deep(.el-pager li.is-active) {
  background: var(--color-accent);
  color: var(--color-on-accent);
}

.user-row {
  display: grid;
  grid-template-columns: auto minmax(0, 1.2fr) minmax(6rem, 0.9fr) auto minmax(4.5rem, 0.7fr);
  align-items: center;
  gap: 0.75rem;
  min-width: 0;
  padding: 0.7rem 0.75rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
}

.user-row:hover {
  border-color: var(--color-border);
  background: var(--color-fill-subtle);
}

.user-row__avatar {
  display: grid;
  width: 2rem;
  height: 2rem;
  place-items: center;
  border-radius: 50%;
  background: var(--color-cool-soft);
  color: var(--color-cool);
  font-size: 0.78rem;
  font-weight: 800;
}

.user-row__name {
  display: grid;
  min-width: 0;
  gap: 0.2rem;
}

.user-row__name strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.8rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-row__name small,
.user-row__role,
.user-row__time {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.user-row__status {
  padding: 0.25rem 0.45rem;
  border-radius: var(--radius-pill);
  font-size: 0.65rem;
  white-space: nowrap;
}

.user-row__status--active {
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.user-row__status--disabled {
  background: var(--color-fill);
  color: var(--color-text-muted);
}

@media (max-width: 56rem) {
  .user-row {
    grid-template-columns: auto minmax(0, 1fr) auto;
  }

  .user-row__role,
  .user-row__time {
    display: none;
  }
}
</style>

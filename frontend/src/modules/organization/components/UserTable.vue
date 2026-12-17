<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { ElAvatar, ElButton, ElEmpty, ElPagination, ElTable, ElTableColumn } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useOrganizationStore } from '../stores/organization.store'
import type { OrganizationUser } from '../stores/organization.store'

const props = withDefaults(defineProps<{ keyword?: string }>(), { keyword: '' })
const store = useOrganizationStore()
const emit = defineEmits<{
  statusChange: [userId: string, status: 'ENABLED' | 'DISABLED']
  edit: [user: OrganizationUser]
  delete: [user: OrganizationUser]
}>()
const { activeDepartment, activeUsers, isRefreshing, isUsersRefreshing, userPage } = storeToRefs(store)
const normalizedKeyword = computed(() => props.keyword.trim().toLowerCase())
const visibleUsers = computed(() => {
  if (!normalizedKeyword.value) return activeUsers.value
  return activeUsers.value.filter((user) =>
    user.name.toLowerCase().includes(normalizedKeyword.value) || user.username.toLowerCase().includes(normalizedKeyword.value))
})
const hasActiveDepartment = computed(() => Boolean(activeDepartment.value))
</script>

<template>
  <div class="user-table">
    <ListSkeleton v-if="isUsersRefreshing && !activeUsers.length" variant="row" :count="5" />
    <ElTable
      v-else-if="visibleUsers.length"
      :data="visibleUsers"
      row-key="id"
      row-class-name="user-row"
      class="user-table__grid"
      :class="{ 'is-refreshing': isUsersRefreshing && !normalizedKeyword }"
      :aria-busy="isUsersRefreshing && !normalizedKeyword"
      aria-label="人员目录"
    >
      <ElTableColumn label="成员" min-width="170">
        <template #default="{ row }">
          <div class="user-member">
            <ElAvatar :size="24" class="user-member__avatar">{{ row.name.slice(0, 1) }}</ElAvatar>
            <span class="user-member__meta">
              <strong :title="row.name">{{ row.name }}</strong>
              <small :title="row.username">{{ row.username }}</small>
            </span>
          </div>
        </template>
      </ElTableColumn>
      <ElTableColumn label="所属部门" min-width="110">
        <template #default="{ row }">{{ row.departmentName || '未分配部门' }}</template>
      </ElTableColumn>
      <ElTableColumn label="角色" min-width="120">
        <template #default="{ row }"><span class="user-table__role">{{ row.roleName || '未分配角色' }}</span></template>
      </ElTableColumn>
      <ElTableColumn label="状态" width="90">
        <template #default="{ row }">
          <span class="status-badge" :class="`is-${row.status}`">
            <i aria-hidden="true"></i>{{ row.status === 'active' ? '正常' : '已禁用' }}
          </span>
        </template>
      </ElTableColumn>
      <ElTableColumn label="最近活跃" min-width="100">
        <template #default="{ row }"><span class="user-table__time">{{ row.lastActive }}</span></template>
      </ElTableColumn>
      <ElTableColumn label="操作" width="190" align="right">
        <template #default="{ row }">
          <ElButton
            link
            type="primary"
            :disabled="store.isCommandRefreshing"
            :data-testid="`user-edit-${row.id}`"
            @click="emit('edit', row)"
          >编辑</ElButton>
          <ElButton
            link
            type="danger"
            :disabled="store.isCommandRefreshing || row.username === 'admin'"
            :data-testid="`user-delete-${row.id}`"
            :aria-label="row.username === 'admin' ? '内置管理员不可删除' : `删除${row.name}`"
            @click="emit('delete', row)"
          >删除</ElButton>
          <ElButton
            link
            :type="row.status === 'active' ? 'danger' : 'primary'"
            :disabled="store.isCommandRefreshing"
            @click="emit('statusChange', row.id, row.status === 'active' ? 'DISABLED' : 'ENABLED')"
          >{{ row.status === 'active' ? '禁用' : '启用' }}</ElButton>
        </template>
      </ElTableColumn>
    </ElTable>
    <ElEmpty
      v-else
      :description="normalizedKeyword ? '没有匹配的成员，请调整搜索关键词' : hasActiveDepartment ? '当前部门暂无成员' : '暂无平台成员'"
      :image-size="72"
    />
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

.user-table__grid {
  --el-table-border-color: var(--color-fill);
  --el-table-header-bg-color: var(--color-surface-inset);
  --el-table-row-hover-bg-color: var(--color-fill-subtle);
  width: 100%;
  transition: opacity 160ms ease;
}

.user-table__grid.is-refreshing {
  opacity: 0.72;
}

.user-table__grid :deep(.el-table__header th) {
  padding: 0.45rem 0;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-muted);
  font-size: 0.72rem;
  font-weight: 600;
}

.user-table__grid :deep(.el-table__cell) {
  padding: 0.42rem 0;
  font-size: 0.78rem;
}

.user-table__grid :deep(.el-table__cell .cell) {
  line-height: 1.4;
}

.user-member {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  min-width: 0;
}

.user-member__avatar {
  flex-shrink: 0;
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.72rem;
  font-weight: 700;
}

.user-member__meta {
  display: flex;
  align-items: baseline;
  gap: 0.45rem;
  min-width: 0;
}

.user-member__meta strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.8rem;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-member__meta small {
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-table__role {
  color: var(--color-text-secondary);
}

.status-badge {
  display: inline-flex;
  align-items: center;
  gap: 0.32rem;
  font-size: 0.75rem;
  font-weight: 500;
  white-space: nowrap;
}

.status-badge i {
  width: 0.38rem;
  height: 0.38rem;
  border-radius: 50%;
  background: currentcolor;
}

.status-badge.is-active {
  color: var(--color-accent);
}

.status-badge.is-disabled {
  color: var(--color-text-muted);
}

.user-table__time {
  color: var(--color-text-muted);
  font-size: 0.74rem;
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
</style>

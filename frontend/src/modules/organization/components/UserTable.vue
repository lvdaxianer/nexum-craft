<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { ElAvatar, ElButton, ElEmpty, ElOption, ElPagination, ElSelect, ElTable, ElTableColumn, ElTag } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useOrganizationStore } from '../stores/organization.store'

const props = withDefaults(defineProps<{ keyword?: string }>(), { keyword: '' })
const store = useOrganizationStore()
const emit = defineEmits<{
  statusChange: [userId: string, status: 'ENABLED' | 'DISABLED']
  roleChange: [userId: string, roleId: string]
}>()
const { activeDepartment, activeUsers, isRefreshing, isUsersRefreshing, userPage } = storeToRefs(store)
const normalizedKeyword = computed(() => props.keyword.trim().toLowerCase())
const visibleUsers = computed(() => {
  if (!normalizedKeyword.value) return activeUsers.value
  return activeUsers.value.filter((user) =>
    user.name.toLowerCase().includes(normalizedKeyword.value) || user.username.toLowerCase().includes(normalizedKeyword.value))
})
const hasActiveDepartment = computed(() => Boolean(activeDepartment.value))

function currentRoleId(roleName: string) {
  return store.roleState.find((role) => role.name === roleName)?.id ?? ''
}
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
      <ElTableColumn label="成员" min-width="180">
        <template #default="{ row }">
          <div class="user-member">
            <ElAvatar :size="32" class="user-member__avatar">{{ row.name.slice(0, 1) }}</ElAvatar>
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
      <ElTableColumn label="角色" min-width="150">
        <template #default="{ row }">
          <ElSelect
            :model-value="currentRoleId(row.roleName)"
            size="small"
            placeholder="分配角色"
            :aria-label="`为${row.name}分配角色`"
            :disabled="store.isCommandRefreshing"
            @change="(roleId: string) => roleId && emit('roleChange', row.id, roleId)"
          >
            <ElOption v-for="role in store.roleState" :key="role.id" :value="role.id" :label="role.name" />
          </ElSelect>
        </template>
      </ElTableColumn>
      <ElTableColumn label="状态" width="90">
        <template #default="{ row }">
          <ElTag :type="row.status === 'active' ? 'success' : 'info'" size="small">
            {{ row.status === 'active' ? '正常' : '已禁用' }}
          </ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn label="最近活跃" min-width="100">
        <template #default="{ row }"><span class="user-table__time">{{ row.lastActive }}</span></template>
      </ElTableColumn>
      <ElTableColumn label="操作" width="84" fixed="right" align="right">
        <template #default="{ row }">
          <ElButton
            link
            :type="row.status === 'active' ? 'warning' : 'primary'"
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
  --el-table-header-bg-color: var(--color-surface-inset);
  --el-table-row-hover-bg-color: var(--color-fill-subtle);
  width: 100%;
  transition: opacity 160ms ease;
}

.user-table__grid.is-refreshing {
  opacity: 0.72;
}

.user-table__grid :deep(.el-table__header th) {
  color: var(--color-text-muted);
  font-size: 0.74rem;
  font-weight: 600;
}

.user-table__grid :deep(.el-table__cell) {
  padding: 0.65rem 0;
  font-size: 0.8rem;
}

.user-member {
  display: flex;
  align-items: center;
  gap: 0.65rem;
  min-width: 0;
}

.user-member__avatar {
  flex-shrink: 0;
  background: var(--color-cool-soft);
  color: var(--color-cool);
  font-weight: 700;
}

.user-member__meta {
  display: grid;
  min-width: 0;
  gap: 0.15rem;
}

.user-member__meta strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.82rem;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-member__meta small,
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

<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { ElAvatar, ElButton, ElDropdown, ElDropdownItem, ElDropdownMenu, ElEmpty, ElPagination, ElTable, ElTableColumn } from 'element-plus'
import { MoreFilled } from '@element-plus/icons-vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useOrganizationStore } from '../stores/organization.store'
import type { OrganizationUser } from '../stores/organization.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = withDefaults(defineProps<{ keyword?: string }>(), { keyword: '' })
const store = useOrganizationStore()
const emit = defineEmits<{
  statusChange: [userId: string, status: 'ENABLED' | 'DISABLED']
  edit: [user: OrganizationUser]
  delete: [user: OrganizationUser]
  clearKeyword: []
}>()
const { activeDepartment, activeUsers, isRefreshing, isUsersRefreshing, userPage } = storeToRefs(store)
const normalizedKeyword = computed(() => props.keyword.trim().toLowerCase())
const visibleUsers = computed(() => {
  if (!normalizedKeyword.value) return activeUsers.value
  return activeUsers.value.filter((user) =>
    user.name.toLowerCase().includes(normalizedKeyword.value) || user.username.toLowerCase().includes(normalizedKeyword.value))
})
const hasActiveDepartment = computed(() => Boolean(activeDepartment.value))

function handleRowCommand(command: string | number | object, row: OrganizationUser): void {
  if (command === 'delete') emit('delete', row)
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
      :aria-label="t('org.userDirAria')"
    >
      <ElTableColumn :label="t('org.memberCol')" min-width="170">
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
      <ElTableColumn :label="t('org.departmentCol')" min-width="110">
        <template #default="{ row }">{{ row.departmentName || t('org.unassignedDept') }}</template>
      </ElTableColumn>
      <ElTableColumn :label="t('org.roleCol2')" min-width="120">
        <template #default="{ row }"><span class="user-table__role">{{ row.roleName || t('org.unassignedRole') }}</span></template>
      </ElTableColumn>
      <ElTableColumn :label="t('org.statusCol')" width="90">
        <template #default="{ row }">
          <span class="status-badge" :class="`is-${row.status}`">
            <i aria-hidden="true"></i>{{ row.status === 'active' ? t('org.statusActive') : t('org.statusDisabled') }}
          </span>
        </template>
      </ElTableColumn>
      <ElTableColumn :label="t('org.lastActiveCol')" min-width="100">
        <template #default="{ row }"><span class="user-table__time">{{ row.lastActive }}</span></template>
      </ElTableColumn>
      <ElTableColumn :label="t('org.actionsCol')" width="170" align="right">
        <template #default="{ row }">
          <div class="user-row-actions">
            <ElButton
              link
              type="primary"
              :disabled="store.isCommandRefreshing"
              :data-testid="`user-edit-${row.id}`"
              @click="emit('edit', row)"
            >{{ t('pj.edit') }}</ElButton>
            <ElButton
              link
              :type="row.status === 'active' ? 'danger' : 'primary'"
              :disabled="store.isCommandRefreshing"
              @click="emit('statusChange', row.id, row.status === 'active' ? 'DISABLED' : 'ENABLED')"
            >{{ row.status === 'active' ? t('org.disable') : t('mk.enable') }}</ElButton>
            <ElDropdown
              trigger="click"
              :disabled="store.isCommandRefreshing"
              @command="handleRowCommand($event, row as OrganizationUser)"
            >
              <ElButton
                link
                class="user-row-actions__more"
                :data-testid="`user-actions-${row.id}`"
                :aria-label="t('org.moreActions', { name: row.name })"
              ><MoreFilled /></ElButton>
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem
                    command="delete"
                    class="is-danger-item"
                    :disabled="row.username === 'admin'"
                    :data-testid="`user-delete-${row.id}`"
                    :title="row.username === 'admin' ? t('org.adminNoDelete') : t('org.deleteName', { name: row.name })"
                  >{{ t('common.delete') }}</ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </div>
        </template>
      </ElTableColumn>
    </ElTable>
    <ElEmpty
      v-else
      :description="normalizedKeyword ? t('org.noMatchUsers') : hasActiveDepartment ? t('org.emptyDeptMembers') : t('org.emptyUsers')"
      :image-size="72"
    >
      <ElButton v-if="normalizedKeyword" data-testid="user-clear-keyword" @click="emit('clearKeyword')">{{ t('org.clearKeyword') }}</ElButton>
    </ElEmpty>
    <ElPagination
      v-if="visibleUsers.length"
      class="user-pagination"
      background
      layout="total, prev, pager, next, jumper"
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
  font-size: 0.87rem;
}

.user-row-actions {
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
}

.user-row-actions :deep(.el-dropdown) {
  vertical-align: middle;
}

.user-row-actions__more {
  padding: 0 0.3rem;
  color: var(--color-text-secondary);
}

.user-row-actions__more :deep(svg) {
  width: 0.95rem;
  height: 0.95rem;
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

<style lang="scss">
.el-dropdown-menu__item.is-danger-item {
  color: var(--color-danger);
}

.el-dropdown-menu__item.is-danger-item:not(.is-disabled):hover {
  background: var(--color-danger-soft);
  color: var(--color-danger);
}
</style>

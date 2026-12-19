<script setup lang="ts">
import { ElButton, ElEmpty, ElTable, ElTableColumn } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useOrganizationStore } from '../stores/organization.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const store = useOrganizationStore()
const emit = defineEmits<{ configure: [roleId: string] }>()
</script>

<template>
  <ElTable v-if="store.roleState.length" :data="store.roleState" row-key="id" class="role-table" :aria-label="t('org.roleTableAria')">
    <ElTableColumn :label="t('org.roleCol')" min-width="180">
      <template #default="{ row }">
        <div class="role-name">
          <span class="role-name__dot" :style="{ background: row.accent }" aria-hidden="true"></span>
          <span class="role-name__meta">
            <strong :title="row.name">{{ row.name }}</strong>
            <small :title="row.code">{{ row.code }}</small>
          </span>
        </div>
      </template>
    </ElTableColumn>
    <ElTableColumn prop="scope" :label="t('org.scopeCol')" min-width="90" align="center" />
    <ElTableColumn :label="t('org.permCountCol')" width="90" align="center">
      <template #default="{ row }">{{ t('org.itemCount', { n: row.permissionCount }) }}</template>
    </ElTableColumn>
    <ElTableColumn :label="t('org.memberCountCol')" width="90" align="center">
      <template #default="{ row }">{{ t('org.peopleCount', { n: row.memberCount }) }}</template>
    </ElTableColumn>
    <ElTableColumn :label="t('org.actionsCol')" width="80" align="right">
      <template #default="{ row }">
        <ElButton link type="primary" :aria-label="t('org.configureAria', { name: row.name })" @click="emit('configure', row.id)">{{ t('org.configure') }}</ElButton>
      </template>
    </ElTableColumn>
  </ElTable>
  <ListSkeleton v-else-if="store.isRefreshing" variant="row" :count="4" />
  <ElEmpty v-else :description="t('org.noRoles')" :image-size="72" />
</template>

<style lang="scss" scoped>
.role-table {
  --el-table-border-color: var(--color-fill);
  --el-table-header-bg-color: var(--color-surface-inset);
  --el-table-row-hover-bg-color: var(--color-fill-subtle);
  width: 100%;
}

.role-table :deep(.el-table__header th) {
  padding: 0.45rem 0;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-muted);
  font-size: 0.72rem;
  font-weight: 600;
}

.role-table :deep(.el-table__cell) {
  padding: 0.42rem 0;
  font-size: 0.78rem;
}

.role-table :deep(.el-table__cell .cell) {
  line-height: 1.4;
}

.role-name {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  min-width: 0;
}

.role-name__dot {
  flex-shrink: 0;
  width: 0.45rem;
  height: 1.1rem;
  border-radius: var(--radius-pill);
}

.role-name__meta {
  display: flex;
  align-items: baseline;
  gap: 0.45rem;
  min-width: 0;
}

.role-name__meta strong {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.8rem;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-name__meta small {
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>

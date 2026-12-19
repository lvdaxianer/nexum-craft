<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElButton, ElEmpty, ElIcon, ElTree } from 'element-plus'
import { Folder, OfficeBuilding } from '@element-plus/icons-vue'
import type { TreeInstance, TreeNodeData } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { buildDepartmentTree, type DepartmentTreeNode } from '../department-tree'
import { useOrganizationStore } from '../stores/organization.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = withDefaults(defineProps<{ keyword?: string }>(), { keyword: '' })
const store = useOrganizationStore()
const emit = defineEmits<{ create: [parentId: string]; edit: [id: string]; remove: [id: string] }>()
const treeRef = ref<TreeInstance>()
const treeData = computed(() => buildDepartmentTree(store.departmentState))

watch(() => props.keyword, (value) => {
  treeRef.value?.filter(value.trim())
})

function filterNode(value: string, data: TreeNodeData) {
  return !value || String(data.name ?? '').includes(value)
}

/**
 * 选择部门并同步人员目录。
 *
 * @param node 被点击的部门节点
 * @returns void
 */
function selectDepartment(node: DepartmentTreeNode) {
  store.selectDepartment(node.id)
}
</script>

<template>
  <div class="department-tree" :aria-label="t('org.deptTreeAria')">
    <ElTree
      v-if="treeData.length"
      ref="treeRef"
      :data="treeData"
      node-key="id"
      :props="{ label: 'name', children: 'children' }"
      :current-node-key="store.activeDepartmentId"
      :filter-node-method="filterNode"
      default-expand-all
      highlight-current
      :expand-on-click-node="false"
      @node-click="selectDepartment"
    >
      <template #default="{ data }">
        <span class="department-node">
          <ElIcon class="department-node__icon" aria-hidden="true">
            <OfficeBuilding v-if="!data.parentId" />
            <Folder v-else />
          </ElIcon>
          <span class="department-node__name" :title="data.name">{{ data.name }}</span>
          <span v-if="data.leadName" class="department-node__lead">{{ t('org.leadPrefix') }}{{ data.leadName }}</span>
          <span class="department-node__count">{{ t('org.peopleCount', { n: data.memberCount }) }}</span>
          <span class="department-node__actions">
            <ElButton link type="primary" size="small" :aria-label="t('org.addSubDeptAria', { name: data.name })" @click.stop="emit('create', data.id)">{{ t('org.addSubDept') }}</ElButton>
            <ElButton link type="primary" size="small" :aria-label="t('org.editAria', { name: data.name })" @click.stop="emit('edit', data.id)">{{ t('pj.edit') }}</ElButton>
            <ElButton link type="danger" size="small" :aria-label="t('org.removeAria', { name: data.name })" @click.stop="emit('remove', data.id)">{{ t('common.delete') }}</ElButton>
          </span>
        </span>
      </template>
    </ElTree>
    <ListSkeleton v-else-if="store.isRefreshing" variant="row" :count="5" />
    <ElEmpty v-else :description="t('org.noDepartments')" :image-size="72" />
  </div>
</template>

<style lang="scss" scoped>
.department-tree {
  min-height: 12rem;
}

.department-tree :deep(.el-tree) {
  --el-tree-node-content-height: 2.05rem;
  --el-tree-node-hover-bg-color: var(--color-fill-subtle);
  background: transparent;
  color: var(--color-text-secondary);
}

.department-tree :deep(.el-tree-node__content) {
  gap: 0.35rem;
  padding: 0 0.5rem;
  border-radius: var(--radius-sm);
}

.department-tree :deep(.el-tree-node.is-current > .el-tree-node__content) {
  background: var(--color-accent-soft);
}

.department-tree :deep(.el-tree-node.is-current > .el-tree-node__content .department-node__name) {
  color: var(--color-accent);
  font-weight: 600;
}

.department-tree :deep(.el-tree-node__expand-icon) {
  color: var(--color-text-muted);
}

.department-node {
  display: flex;
  flex: 1;
  align-items: center;
  gap: 0.5rem;
  min-width: 0;
  padding-right: 0.25rem;
}

.department-node__icon {
  flex-shrink: 0;
  color: var(--color-text-muted);
}

.department-node__name {
  overflow: hidden;
  color: var(--color-text-primary);
  font-size: 0.8rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.department-node__lead {
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.department-node__count {
  flex-shrink: 0;
  margin-left: 0.15rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  font-variant-numeric: tabular-nums;
}

.department-node__actions {
  display: inline-flex;
  gap: 0.35rem;
  margin-left: auto;
  opacity: 0;
  transition: opacity 140ms ease;
}

.department-node:hover .department-node__actions,
.department-node:focus-within .department-node__actions {
  opacity: 1;
}

.department-tree :deep(.el-tree-node__content:hover) .department-node__actions {
  opacity: 1;
}

@media (hover: none), (max-width: 48rem) {
  .department-node__lead {
    display: none;
  }

  .department-node__actions {
    opacity: 1;
  }
}

@media (prefers-reduced-motion: reduce) {
  .department-node__actions {
    transition: none;
  }
}
</style>

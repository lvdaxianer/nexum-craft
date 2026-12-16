<script setup lang="ts">
import { computed } from 'vue'
import { ElTree } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useOrganizationStore } from '../stores/organization.store'

interface DepartmentNode {
  id: string
  name: string
  parentId?: string | null
  memberCount: number
  children?: DepartmentNode[]
}

const store = useOrganizationStore()
const emit = defineEmits<{ edit: [id: string]; remove: [id: string] }>()

const treeData = computed<DepartmentNode[]>(() =>
  store.departmentState
    .filter((department) => !department.parentId)
    .map((department) => ({
      id: department.id,
      name: department.name,
      parentId: department.parentId,
      memberCount: department.memberCount,
      children: department.children
        .map((childId) => store.getDepartmentById(childId))
        .filter((child): child is NonNullable<typeof child> => Boolean(child))
        .map((child) => ({ id: child.id, name: child.name, parentId: child.parentId, memberCount: child.memberCount })),
    })),
)

/**
 * 选择部门并同步人员目录。
 *
 * @param node 被点击的部门节点
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function selectDepartment(node: DepartmentNode) {
  store.selectDepartment(node.id)
}
</script>

<template>
  <div class="department-tree" aria-label="部门树">
    <ElTree
      v-if="treeData.length"
      :data="treeData"
      node-key="id"
      :props="{ label: 'name' }"
      :current-node-key="store.activeDepartmentId"
      default-expand-all
      highlight-current
      :expand-on-click-node="false"
      @node-click="selectDepartment"
    >
      <template #default="{ data }">
        <span class="department-node">
          <span class="department-node__name">{{ data.name }}</span>
          <span class="department-node__count">{{ data.memberCount }}</span>
          <span class="department-node__actions">
            <button type="button" @click.stop="emit('edit', data.id)">编辑</button>
            <button type="button" @click.stop="emit('remove', data.id)">删除</button>
          </span>
        </span>
      </template>
    </ElTree>
    <ListSkeleton v-else-if="store.isRefreshing" variant="row" :count="5" />
    <div v-else class="department-tree__empty" role="status">暂无可访问的部门</div>
  </div>
</template>

<style lang="scss" scoped>
.department-tree {
  display: grid;
  gap: 0.5rem;
}

.department-tree :deep(.el-tree) {
  --el-tree-node-content-height: 2.55rem;
  --el-tree-node-hover-bg-color: var(--color-accent-soft);
  --el-tree-text-color: var(--color-text-secondary);
  background: transparent;
}

.department-tree :deep(.el-tree-node__content) {
  gap: 0.45rem;
  padding: 0 0.6rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
}

.department-tree :deep(.el-tree-node__content:hover) {
  border-color: var(--color-accent-soft-strong);
}

.department-tree :deep(.el-tree-node.is-current > .el-tree-node__content) {
  border-color: var(--color-accent-soft-strong);
  background: var(--color-accent-soft);
  color: var(--color-text-primary);
}

.department-tree :deep(.el-tree-node.is-current > .el-tree-node__content .department-node__name) {
  color: var(--color-accent);
}

.department-tree :deep(.el-tree-node__expand-icon) {
  color: var(--color-text-muted);
}

.department-node {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.45rem;
  width: 100%;
  min-width: 0;
}

.department-node__name {
  overflow: hidden;
  font-size: 0.82rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.department-node__count {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.department-node__actions {
  display: inline-flex;
  gap: 0.35rem;
  margin-left: auto;
}

.department-node__actions button {
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.62rem;
}

.department-tree__empty {
  min-height: 8rem;
  padding: 1rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-align: center;
}
</style>

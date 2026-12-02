<script setup lang="ts">
import { computed } from 'vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const roots = computed(() => store.departmentState.filter((department) => department.id === 'dept-rd' || department.id === 'dept-product'))

/**
 * 选择部门并同步人员目录。
 *
 * @param id 部门标识
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function selectDepartment(id: string) {
  store.selectDepartment(id)
}
</script>

<template>
  <div class="department-tree" role="tree" aria-label="部门树">
    <template v-if="roots.length">
      <div v-for="department in roots" :key="department.id" class="department-tree__branch">
        <button
          class="department-node department-node--root"
          :class="{ 'department-node--active': store.activeDepartmentId === department.id }"
          type="button"
          role="treeitem"
          :aria-selected="store.activeDepartmentId === department.id"
          @click="selectDepartment(department.id)"
        >
          <span class="department-node__chevron" aria-hidden="true">{{ department.children.length ? '⌄' : '·' }}</span>
          <span class="department-node__name">{{ department.name }}</span>
          <span class="department-node__count">{{ department.memberCount }}</span>
        </button>

        <div v-if="department.children.length" class="department-tree__children" role="group">
          <template v-for="childId in department.children" :key="childId">
            <button
              v-if="store.getDepartmentById(childId)"
              class="department-node"
              :class="{ 'department-node--active': store.activeDepartmentId === childId }"
              type="button"
              role="treeitem"
              :aria-selected="store.activeDepartmentId === childId"
              @click="selectDepartment(childId)"
            >
              <span class="department-node__chevron" aria-hidden="true">↳</span>
              <span class="department-node__name">{{ store.getDepartmentById(childId)?.name }}</span>
              <span class="department-node__count">{{ store.getDepartmentById(childId)?.memberCount }}</span>
            </button>
          </template>
        </div>
      </div>
    </template>
    <div v-else class="department-tree__empty" role="status">暂无可访问的部门</div>
  </div>
</template>

<style lang="scss" scoped>
.department-tree {
  display: grid;
  gap: 0.5rem;
}

.department-tree__branch {
  display: grid;
  gap: 0.3rem;
}

.department-tree__children {
  display: grid;
  gap: 0.25rem;
  padding-left: 1rem;
}

.department-node {
  display: grid;
  grid-template-columns: 1.25rem minmax(0, 1fr) auto;
  align-items: center;
  gap: 0.45rem;
  width: 100%;
  min-height: 2.55rem;
  padding: 0.45rem 0.6rem;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  text-align: left;
}

.department-node:hover,
.department-node--active {
  border-color: rgba(110, 231, 183, 0.2);
  background: rgba(110, 231, 183, 0.08);
  color: var(--color-text-primary);
}

.department-node--active .department-node__name {
  color: var(--color-accent);
}

.department-node__chevron,
.department-node__count {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.department-node__name {
  overflow: hidden;
  font-size: 0.82rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.department-tree__empty {
  min-height: 8rem;
  padding: 1rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-align: center;
}
</style>

# 组织管理页面 Element Plus 组件化改造 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 用 Element Plus 标准组件重构部门架构、人员管理与角色管理抽屉，修复三级部门丢失与窄屏无法操作问题，并保持现有接口和测试锚点不变。

**Architecture:** 抽离纯函数 `buildDepartmentTree` 统一递归构建部门树，供 `ElTree` 展示与 `ElTreeSelect` 父级选择复用；`UserTable` 改为带 `row-key="id"` 的 `ElTable`，通过 `row-class-name="user-row"` 兼容既有测试；三个抽屉统一使用 `ElForm` 内联校验与 `ElSelect`/`ElInputNumber`。

**Tech Stack:** Vue 3 (`<script setup lang="ts">`)、Pinia、Element Plus 2.14、`@element-plus/icons-vue`、Vitest + `@vue/test-utils` (happy-dom)、Playwright。

---

## 文件结构

- Create: `frontend/src/modules/organization/department-tree.ts` — 递归构建部门树、收集子树 ID（防止父级循环挂载）。
- Create: `frontend/src/modules/organization/department-tree.spec.ts` — 树构建与循环防护单元测试。
- Modify: `frontend/src/modules/organization/stores/organization.store.ts` — 新增 `clearDepartmentFilter()` 支持“全部部门”筛选。
- Modify: `frontend/src/modules/organization/stores/organization.store.spec.ts` — 补充清除部门筛选测试。
- Modify: `frontend/src/modules/organization/components/DepartmentTree.vue` — 递归树、搜索过滤、负责人/人数徽标与 `ElButton` 操作。
- Modify: `frontend/src/modules/organization/pages/DepartmentManagePage.vue` — 面板搜索框、`ElForm` + `ElTreeSelect` + `ElInputNumber` 抽屉。
- Modify: `frontend/src/modules/organization/pages/DepartmentManagePage.spec.ts` — 多级部门渲染、搜索与表单校验测试。
- Modify: `frontend/src/modules/organization/components/UserTable.vue` — 带表头的 `ElTable`、`ElAvatar`、`ElSelect`、`ElTag` 与 `ElEmpty`。
- Modify: `frontend/src/modules/organization/pages/UserManagePage.vue` — 部门筛选 + 关键字工具栏、`ElForm` + `ElSelect` 添加用户抽屉。
- Modify: `frontend/src/modules/organization/pages/UserManagePage.spec.ts` — 表格列渲染、筛选与刷新防闪烁测试。
- Modify: `frontend/src/modules/organization/pages/RoleManagePage.vue` — `ElForm` + 多选 `ElSelect` 角色抽屉。
- Modify: `frontend/src/modules/organization/pages/RoleManagePage.spec.ts` — 角色抽屉组件与必填校验测试。

所有 `git commit` 均遵循项目规范：中文 Conventional Commit + emoji + 非空 body + `Refs:` footer。

---

### Task 1: 部门树纯函数与 Store 全部部门筛选

**Files:**
- Create: `frontend/src/modules/organization/department-tree.ts`
- Test: `frontend/src/modules/organization/department-tree.spec.ts`
- Modify: `frontend/src/modules/organization/stores/organization.store.ts`
- Test: `frontend/src/modules/organization/stores/organization.store.spec.ts`

- [ ] **Step 1: 编写失败的单元测试**

创建 `frontend/src/modules/organization/department-tree.spec.ts`：

```ts
import { describe, expect, it } from 'vitest'
import { organizationDepartmentFixtures } from '@/mock/fixtures/organization.fixture'
import { buildDepartmentTree, collectDepartmentSubtreeIds } from './department-tree'

describe('buildDepartmentTree', () => {
  it('recursively builds all department levels including third-level teams', () => {
    const tree = buildDepartmentTree(organizationDepartmentFixtures)
    expect(tree.map((node) => node.name)).toEqual(['研发中心', '产品中心'])
    const rd = tree[0]
    expect(rd.children.map((node) => node.name)).toEqual(['前端组', '后端组', '测试组'])
    expect(rd.children[1].children.map((node) => node.name)).toEqual(['支付小组'])
  })

  it('collects the subtree ids for parent selection exclusion', () => {
    const tree = buildDepartmentTree(organizationDepartmentFixtures)
    expect(Array.from(collectDepartmentSubtreeIds('dept-backend', tree))).toEqual(['dept-backend', 'dept-payment'])
  })

  it('treats cyclic references as roots without infinite recursion', () => {
    const tree = buildDepartmentTree([
      { id: 'a', name: 'A', parentId: 'b', leadName: '', memberCount: 0, children: ['b'] },
      { id: 'b', name: 'B', parentId: 'a', leadName: '', memberCount: 0, children: ['a'] },
    ])
    expect(tree).toHaveLength(2)
  })
})
```

在 `frontend/src/modules/organization/stores/organization.store.spec.ts` 的 `describe` 内追加：

```ts
  it('clears the active department filter and loads users across all departments', async () => {
    const store = useOrganizationStore()
    await store.loadOrganization()
    expect(store.activeDepartmentId).toBe('dept-rd')

    store.clearDepartmentFilter()

    expect(store.activeDepartmentId).toBe('')
    await vi.waitFor(() => expect(store.isUsersRefreshing).toBe(false))
    expect(store.userPage.total).toBe(4)
  })
```

并在该文件首行补充 `import { vi } from 'vitest'`（合并到已有的 vitest 导入中）。

- [ ] **Step 2: 运行测试确认失败**

Run: `cd frontend && npx vitest run src/modules/organization/department-tree.spec.ts src/modules/organization/stores/organization.store.spec.ts`
Expected: FAIL，提示 `Cannot find module './department-tree'` 且 `store.clearDepartmentFilter is not a function`。

- [ ] **Step 3: 实现 `department-tree.ts` 与 `clearDepartmentFilter`**

创建 `frontend/src/modules/organization/department-tree.ts`：

```ts
import type { Department } from './stores/organization.store'

export interface DepartmentTreeNode {
  id: string
  name: string
  parentId?: string | null
  leadName: string
  memberCount: number
  children: DepartmentTreeNode[]
}

function hasCycle(node: DepartmentTreeNode, nodes: Map<string, DepartmentTreeNode>): boolean {
  const visited = new Set<string>([node.id])
  let current = node.parentId ? nodes.get(node.parentId) : undefined
  while (current) {
    if (visited.has(current.id)) return true
    visited.add(current.id)
    current = current.parentId ? nodes.get(current.parentId) : undefined
  }
  return false
}

export function buildDepartmentTree(departments: Department[]): DepartmentTreeNode[] {
  const nodes = new Map<string, DepartmentTreeNode>()
  departments.forEach((department) => {
    nodes.set(department.id, {
      id: department.id,
      name: department.name,
      parentId: department.parentId,
      leadName: department.leadName,
      memberCount: department.memberCount,
      children: [],
    })
  })
  const roots: DepartmentTreeNode[] = []
  nodes.forEach((node) => {
    const parent = node.parentId ? nodes.get(node.parentId) : undefined
    if (parent && parent.id !== node.id && !hasCycle(node, nodes)) {
      parent.children.push(node)
    } else {
      roots.push(node)
    }
  })
  return roots
}

export function collectDepartmentSubtreeIds(rootId: string, nodes: DepartmentTreeNode[]): Set<string> {
  const result = new Set<string>()
  const stack = [...nodes]
  while (stack.length) {
    const current = stack.pop()!
    if (current.id === rootId) {
      const collect = (target: DepartmentTreeNode) => {
        result.add(target.id)
        target.children.forEach(collect)
      }
      collect(current)
      break
    }
    stack.push(...current.children)
  }
  return result
}
```

在 `frontend/src/modules/organization/stores/organization.store.ts` 中：
1. 新增 `const isAllDepartmentsSelected = shallowRef(false)`。
2. 在 `loadOrganization` 中将默认选中首部门的判断改为：
```ts
      if (!isAllDepartmentsSelected.value && !getDepartmentById(activeDepartmentId.value)) {
        activeDepartmentId.value = departments.items[0]?.id ?? ''
      }
```
3. 在 `selectDepartment(id: string)` 内首行增加 `isAllDepartmentsSelected.value = false`。
4. 新增函数并在 `return` 中导出 `clearDepartmentFilter`：
```ts
  function clearDepartmentFilter() {
    if (!activeDepartmentId.value && isAllDepartmentsSelected.value) return
    isAllDepartmentsSelected.value = true
    activeDepartmentId.value = ''
    void loadUsers(DEFAULT_PAGE)
  }
```

- [ ] **Step 4: 运行测试确认通过**

Run: `cd frontend && npx vitest run src/modules/organization/department-tree.spec.ts src/modules/organization/stores/organization.store.spec.ts`
Expected: PASS（2 个测试文件全部通过）。

- [ ] **Step 5: Commit**

```bash
git add frontend/src/modules/organization/department-tree.ts frontend/src/modules/organization/department-tree.spec.ts frontend/src/modules/organization/stores/organization.store.ts frontend/src/modules/organization/stores/organization.store.spec.ts
git commit -m "$(cat <<'EOF'
✨ feat(organization): 新增递归部门树构建与全部部门筛选

抽离递归部门树构建纯函数，修复三级及以下部门无法挂载的问题，
并提供子树 ID 收集用于父级选择排重；Store 支持清除部门筛选查看全部人员。

Refs: docs/superpowers/plans/2026-12-17-organization-component-library.md Task 1
EOF
)"
```

---

### Task 2: 部门架构页组件化（递归 ElTree + 搜索 + ElForm 抽屉）

**Files:**
- Modify: `frontend/src/modules/organization/components/DepartmentTree.vue`
- Modify: `frontend/src/modules/organization/pages/DepartmentManagePage.vue`
- Test: `frontend/src/modules/organization/pages/DepartmentManagePage.spec.ts`

- [ ] **Step 1: 编写失败的页面测试**

在 `frontend/src/modules/organization/pages/DepartmentManagePage.spec.ts` 的 `describe` 内追加：

```ts
  it('renders nested departments and filters the tree by keyword', async () => {
    const wrapper = mount(DepartmentManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('支付小组'))

    const search = wrapper.get('[data-testid="department-search"]')
    await search.setValue('产品')
    await vi.waitFor(() => {
      expect(wrapper.find('.el-tree-node[data-key="dept-rd"]').exists()).toBe(false)
      expect(wrapper.text()).toContain('产品中心')
    })
  })

  it('validates department form inline and supports creating a child department', async () => {
    const wrapper = mount(DepartmentManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('研发中心'))

    await wrapper.get('[data-testid="department-create"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('.el-drawer').exists()).toBe(true))
    await wrapper.get('#department-edit-form button[type="submit"], .el-drawer__footer button.el-button--primary').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入部门名称'))
    expect(wrapper.find('select').exists()).toBe(false)
  })
```

- [ ] **Step 2: 运行测试确认失败**

Run: `cd frontend && npx vitest run src/modules/organization/pages/DepartmentManagePage.spec.ts`
Expected: FAIL，找不到 `[data-testid="department-search"]`，且“支付小组”未渲染。

- [ ] **Step 3: 改造 `DepartmentTree.vue`**

将 `frontend/src/modules/organization/components/DepartmentTree.vue` 替换为：

```vue
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { ElButton, ElEmpty, ElIcon, ElTag, ElTree } from 'element-plus'
import { Folder, OfficeBuilding } from '@element-plus/icons-vue'
import type { TreeInstance } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { buildDepartmentTree, type DepartmentTreeNode } from '../department-tree'
import { useOrganizationStore } from '../stores/organization.store'

const props = withDefaults(defineProps<{ keyword?: string }>(), { keyword: '' })
const store = useOrganizationStore()
const emit = defineEmits<{ create: [parentId: string]; edit: [id: string]; remove: [id: string] }>()
const treeRef = ref<TreeInstance>()
const treeData = computed(() => buildDepartmentTree(store.departmentState))

watch(() => props.keyword, (value) => {
  treeRef.value?.filter(value.trim())
})

function filterNode(value: string, data: DepartmentTreeNode) {
  return !value || data.name.includes(value)
}

function selectDepartment(node: DepartmentTreeNode) {
  store.selectDepartment(node.id)
}
</script>

<template>
  <div class="department-tree" aria-label="部门树">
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
          <span v-if="data.leadName" class="department-node__lead">负责人：{{ data.leadName }}</span>
          <ElTag class="department-node__count" size="small" effect="plain" type="info">{{ data.memberCount }} 人</ElTag>
          <span class="department-node__actions">
            <ElButton link type="primary" size="small" :aria-label="`在${data.name}下新增子部门`" @click.stop="emit('create', data.id)">新增子部门</ElButton>
            <ElButton link type="primary" size="small" :aria-label="`编辑${data.name}`" @click.stop="emit('edit', data.id)">编辑</ElButton>
            <ElButton link type="danger" size="small" :aria-label="`删除${data.name}`" @click.stop="emit('remove', data.id)">删除</ElButton>
          </span>
        </span>
      </template>
    </ElTree>
    <ListSkeleton v-else-if="store.isRefreshing" variant="row" :count="5" />
    <ElEmpty v-else description="暂无可访问的部门" :image-size="72" />
  </div>
</template>

<style lang="scss" scoped>
.department-tree { min-height: 12rem; }
.department-tree :deep(.el-tree) { --el-tree-node-content-height: 2.75rem; background: transparent; color: var(--color-text-secondary); }
.department-tree :deep(.el-tree-node__content) { gap: 0.35rem; padding: 0 0.65rem; border-radius: var(--radius-md); }
.department-tree :deep(.el-tree-node__content:hover) { background: var(--color-fill-subtle); }
.department-tree :deep(.el-tree-node.is-current > .el-tree-node__content) { background: var(--color-accent-soft); }
.department-tree :deep(.el-tree-node.is-current > .el-tree-node__content .department-node__name) { color: var(--color-accent); font-weight: 600; }
.department-tree :deep(.el-tree-node.is-hidden) { display: none; }
.department-node { display: flex; flex: 1; align-items: center; gap: 0.5rem; min-width: 0; padding-right: 0.25rem; }
.department-node__icon { flex-shrink: 0; color: var(--color-text-muted); }
.department-node__name { overflow: hidden; color: var(--color-text-primary); font-size: 0.84rem; text-overflow: ellipsis; white-space: nowrap; }
.department-node__lead { overflow: hidden; color: var(--color-text-muted); font-size: 0.72rem; text-overflow: ellipsis; white-space: nowrap; }
.department-node__count { flex-shrink: 0; margin-left: 0.25rem; }
.department-node__actions { display: inline-flex; gap: 0.35rem; margin-left: auto; opacity: 0; transition: opacity 140ms ease; }
.department-node:hover .department-node__actions, .department-node:focus-within .department-node__actions { opacity: 1; }
@media (max-width: 48rem) { .department-node__lead { display: none; } .department-node__actions { opacity: 1; } }
@media (prefers-reduced-motion: reduce) { .department-node__actions { transition: none; } }
</style>
```

- [ ] **Step 4: 改造 `DepartmentManagePage.vue`**

将 `frontend/src/modules/organization/pages/DepartmentManagePage.vue` 的 `<script setup>` 与抽屉部分更新为：

```vue
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElInputNumber, ElMessageBox, ElOption, ElTreeSelect, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import type { DepartmentInput } from '../api'
import { buildDepartmentTree, collectDepartmentSubtreeIds, type DepartmentTreeNode } from '../department-tree'
import DepartmentTree from '../components/DepartmentTree.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { departmentState, errorMessage, isCommandRefreshing, isRefreshing } = storeToRefs(store)
const showDialog = ref(false)
const editingId = ref<string | null>(null)
const keyword = ref('')
const formRef = ref<FormInstance>()
const form = ref<DepartmentInput>({ name: '', parentId: null, sortOrder: 0 })
const rules: FormRules<DepartmentInput> = {
  name: [{ required: true, message: '请输入部门名称', trigger: 'blur' }],
}
onMounted(() => { void store.loadOrganization() })

const excludedParentIds = computed(() => editingId.value
  ? collectDepartmentSubtreeIds(editingId.value, buildDepartmentTree(departmentState.value))
  : new Set<string>())

function toSelectNode(node: DepartmentTreeNode): { value: string; label: string; disabled: boolean; children: ReturnType<typeof toSelectNode>[] } {
  return {
    value: node.id,
    label: node.name,
    disabled: excludedParentIds.value.has(node.id),
    children: node.children.map(toSelectNode),
  }
}

const parentOptions = computed(() => buildDepartmentTree(departmentState.value).map(toSelectNode))

function openCreate(parentId: string | null = null) {
  editingId.value = null
  form.value = { name: '', parentId, sortOrder: 0 }
  errorMessage.value = ''
  showDialog.value = true
}

function openEdit(id: string) {
  const department = store.getDepartmentById(id)
  if (!department) return
  editingId.value = id
  form.value = { name: department.name, parentId: department.parentId ?? null, sortOrder: 0 }
  errorMessage.value = ''
  showDialog.value = true
}

async function submit() {
  if (!await formRef.value?.validate().catch(() => false)) return
  const success = editingId.value
    ? await store.updateDepartment(editingId.value, form.value)
    : await store.createDepartment(form.value)
  if (success) showDialog.value = false
}

async function remove(id: string) {
  const department = store.getDepartmentById(id)
  if (!department) return
  try {
    await ElMessageBox.confirm(`删除“${department.name}”？删除后会保留历史审计记录。`, '确认删除部门？', { type: 'warning' })
    await store.deleteDepartment(id)
  } catch {
    return
  }
}
</script>
```

模板关键变更：
- 主按钮改为 `<ElButton data-testid="department-create" type="primary" :icon="Plus" :disabled="isCommandRefreshing" @click="openCreate()">新建部门</ElButton>`（保留原有类名或改为实心主按钮，去掉手写边框覆盖）。
- 面板头部 `<div class="surface-panel__heading">` 内增加：
```vue
        <ElInput v-model="keyword" data-testid="department-search" class="panel-search" clearable placeholder="搜索部门名称" aria-label="搜索部门名称" />
```
- 树组件改为 `<DepartmentTree :keyword="keyword" @create="openCreate" @edit="openEdit" @remove="remove" />`。
- 抽屉主体改为：
```vue
      <ElForm ref="formRef" id="department-edit-form" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <ElFormItem label="部门名称" prop="name">
          <ElInput v-model="form.name" maxlength="50" placeholder="请输入部门名称" />
        </ElFormItem>
        <ElFormItem label="上级部门" prop="parentId">
          <ElTreeSelect
            v-model="form.parentId"
            :data="parentOptions"
            check-strictly
            clearable
            default-expand-all
            placeholder="无上级部门"
            style="width: 100%"
          />
        </ElFormItem>
        <ElFormItem label="排序值" prop="sortOrder">
          <ElInputNumber v-model="form.sortOrder" :min="0" :precision="0" controls-position="right" style="width: 100%" />
        </ElFormItem>
      </ElForm>
```
- 底部保存按钮增加 `data-testid="department-submit"`。
- 样式中删除 `.organization-form select` 等原生表单样式，新增 `.panel-search { width: 14rem; }`，并在 `@media (max-width: 40rem)` 下让 `.surface-panel__heading` 纵向排列、`.panel-search { width: 100%; }`。

- [ ] **Step 5: 运行测试与类型检查**

Run: `cd frontend && npx vitest run src/modules/organization/pages/DepartmentManagePage.spec.ts && npm run typecheck`
Expected: PASS，类型检查无报错。

- [ ] **Step 6: Commit**

```bash
git add frontend/src/modules/organization/components/DepartmentTree.vue frontend/src/modules/organization/pages/DepartmentManagePage.vue frontend/src/modules/organization/pages/DepartmentManagePage.spec.ts
git commit -m "$(cat <<'EOF'
♻️ refactor(organization): 用 Element Plus 重构部门架构页

部门树支持完整多级渲染、关键字过滤、负责人与人数徽标及行内操作；
抽屉表单改用 ElForm 内联校验、ElTreeSelect 树形父级选择与 ElInputNumber。

Refs: docs/superpowers/plans/2026-12-17-organization-component-library.md Task 2
EOF
)"
```

---

### Task 3: 人员管理页组件化（ElTable + 筛选工具栏 + ElForm 抽屉）

**Files:**
- Modify: `frontend/src/modules/organization/components/UserTable.vue`
- Modify: `frontend/src/modules/organization/pages/UserManagePage.vue`
- Test: `frontend/src/modules/organization/pages/UserManagePage.spec.ts`

- [ ] **Step 1: 编写失败的页面测试**

在 `frontend/src/modules/organization/pages/UserManagePage.spec.ts` 的 `describe` 内追加：

```ts
  it('renders a real table header and filters users by keyword', async () => {
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.find('.user-row').exists()).toBe(true))

    expect(wrapper.get('.el-table__header').text()).toContain('成员')
    expect(wrapper.get('.el-table__header').text()).toContain('状态')

    await wrapper.get('[data-testid="user-search"]').setValue('不存在的成员')
    await vi.waitFor(() => expect(wrapper.find('.user-row').exists()).toBe(false))
    expect(wrapper.text()).toContain('没有匹配的成员')
  })

  it('uses Element Plus selects in the create-user drawer and validates required fields', async () => {
    const wrapper = mount(UserManagePage, {
      global: { plugins: [createPinia()] },
    })
    await wrapper.get('[data-testid="user-create"]').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('.el-drawer').exists()).toBe(true))

    expect(wrapper.find('.el-drawer select').exists()).toBe(false)
    await wrapper.get('.el-drawer__footer button.el-button--primary').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入登录名'))
    expect(wrapper.text()).toContain('请输入初始密码')
  })
```

- [ ] **Step 2: 运行测试确认失败**

Run: `cd frontend && npx vitest run src/modules/organization/pages/UserManagePage.spec.ts`
Expected: FAIL，找不到 `.el-table__header` 与 `[data-testid="user-search"]`。

- [ ] **Step 3: 改造 `UserTable.vue`**

将 `frontend/src/modules/organization/components/UserTable.vue` 替换为：

```vue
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
      v-loading="isUsersRefreshing && !normalizedKeyword"
      :data="visibleUsers"
      row-key="id"
      row-class-name="user-row"
      class="user-table__grid"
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
    <ElEmpty v-else :description="normalizedKeyword ? '没有匹配的成员，请调整搜索关键词' : hasActiveDepartment ? '当前部门暂无成员' : '暂无平台成员'" :image-size="72" />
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
.user-table { display: grid; gap: 0.8rem; }
.user-table__grid { width: 100%; --el-table-header-bg-color: var(--color-surface-inset); --el-table-row-hover-bg-color: var(--color-fill-subtle); }
.user-table__grid :deep(.el-table__header th) { color: var(--color-text-muted); font-size: 0.74rem; font-weight: 600; }
.user-table__grid :deep(.el-table__cell) { padding: 0.65rem 0; font-size: 0.8rem; }
.user-member { display: flex; align-items: center; gap: 0.65rem; min-width: 0; }
.user-member__avatar { flex-shrink: 0; background: var(--color-cool-soft); color: var(--color-cool); font-weight: 700; }
.user-member__meta { display: grid; min-width: 0; gap: 0.15rem; }
.user-member__meta strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.82rem; font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.user-member__meta small, .user-table__time { color: var(--color-text-muted); font-size: 0.74rem; }
.user-pagination { justify-content: end; margin-top: 0.2rem; }
.user-pagination :deep(.el-pager li), .user-pagination :deep(.btn-prev), .user-pagination :deep(.btn-next) { background: var(--color-surface-inset); color: var(--color-text-secondary); }
.user-pagination :deep(.el-pager li.is-active) { background: var(--color-accent); color: var(--color-on-accent); }
</style>
```

- [ ] **Step 4: 改造 `UserManagePage.vue`**

脚本部分引入 `ElForm, ElFormItem, ElOption, ElSelect, type FormInstance, type FormRules` 与 `Plus` 图标，新增：

```ts
const keyword = ref('')
const formRef = ref<FormInstance>()
const rules: FormRules<UserInput> = {
  username: [{ required: true, message: '请输入登录名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入初始密码', trigger: 'blur' }],
  displayName: [{ required: true, message: '请输入展示名称', trigger: 'blur' }],
}

async function submitUser() {
  if (!await formRef.value?.validate().catch(() => false)) return
  if (await store.createUser(form.value)) showCreateDialog.value = false
}
```

模板变更：
- 主按钮改为 `<ElButton data-testid="user-create" type="primary" :icon="Plus" :disabled="isCommandRefreshing" @click="openCreateDialog">添加用户</ElButton>`。
- 移除无效的 `<ElButton class="text-action">筛选</ElButton>`，替换为工具栏：
```vue
        <div class="user-toolbar">
          <ElSelect
            :model-value="store.activeDepartmentId"
            clearable
            placeholder="全部部门"
            aria-label="按部门筛选人员"
            @update:model-value="(id: string) => id ? store.selectDepartment(id) : store.clearDepartmentFilter()"
          >
            <ElOption v-for="department in departmentState" :key="department.id" :value="department.id" :label="department.name" />
          </ElSelect>
          <ElInput v-model="keyword" data-testid="user-search" clearable placeholder="搜索姓名或账号" aria-label="搜索姓名或账号" />
        </div>
```
- 人员目录计数移到摘要行：`<div class="surface-panel__summary"><span>{{ store.activeDepartment?.name || '全部部门' }}</span><span>{{ store.activeUsers.length }} 位成员</span></div>`。
- `<UserTable v-if="!isPermissionDenied" :keyword="keyword" @status-change="handleStatusChange" @role-change="handleRoleChange" />`。
- 抽屉主体改为 `ElForm` + 3 个必填 `ElFormItem` + 部门单选 `ElSelect`（`clearable placeholder="未分配部门"`）+ 角色多选 `ElSelect`（`multiple collapse-tags :max-collapse-tags="2" placeholder="请选择初始角色"`）。
- 补充 `.user-toolbar { display: flex; gap: 0.5rem; } .user-toolbar .el-select { width: 10.5rem; } .user-toolbar .el-input { width: 12rem; }` 及窄屏换行样式。

- [ ] **Step 5: 运行测试与类型检查**

Run: `cd frontend && npx vitest run src/modules/organization/pages/UserManagePage.spec.ts src/modules/organization/stores/organization.store.spec.ts && npm run typecheck`
Expected: PASS（含延迟刷新期间 `.user-row` DOM 引用保持不变的防闪烁用例）。

- [ ] **Step 6: Commit**

```bash
git add frontend/src/modules/organization/components/UserTable.vue frontend/src/modules/organization/pages/UserManagePage.vue frontend/src/modules/organization/pages/UserManagePage.spec.ts
git commit -m "$(cat <<'EOF'
♻️ refactor(organization): 用 ElTable 与标准表单重构人员管理页

人员目录改为带表头的 ElTable，统一展示成员、部门、角色选择、状态标签与启停操作，
补充部门筛选和关键字搜索；添加用户抽屉改用 ElForm 校验与 ElSelect 多选角色。

Refs: docs/superpowers/plans/2026-12-17-organization-component-library.md Task 3
EOF
)"
```

---

### Task 4: 角色管理抽屉表单统一为 Element Plus 组件

**Files:**
- Modify: `frontend/src/modules/organization/pages/RoleManagePage.vue`
- Test: `frontend/src/modules/organization/pages/RoleManagePage.spec.ts`

- [ ] **Step 1: 编写失败的测试**

在 `frontend/src/modules/organization/pages/RoleManagePage.spec.ts` 的 `describe` 内追加：

```ts
  it('uses Element Plus form controls and validates role code and name', async () => {
    const wrapper = mount(RoleManagePage, {
      global: { plugins: [createPinia()] },
    })
    await vi.waitFor(() => expect(wrapper.text()).toContain('平台管理员'))
    await wrapper.get('.page-heading__action').trigger('click')
    await vi.waitFor(() => expect(wrapper.find('.el-drawer').exists()).toBe(true))

    expect(wrapper.find('.el-drawer select').exists()).toBe(false)
    expect(wrapper.findAllComponents({ name: 'ElSelect' }).length).toBeGreaterThan(0)
    await wrapper.get('.el-drawer__footer button.el-button--primary').trigger('click')
    await vi.waitFor(() => expect(wrapper.text()).toContain('请输入角色编码'))
    expect(wrapper.text()).toContain('请输入角色名称')
  })
```

- [ ] **Step 2: 运行测试确认失败**

Run: `cd frontend && npx vitest run src/modules/organization/pages/RoleManagePage.spec.ts`
Expected: FAIL，抽屉内仍存在原生 `<select>`，且无内联校验提示。

- [ ] **Step 3: 改造 `RoleManagePage.vue`**

- 引入 `ElForm, ElFormItem, ElOption, ElSelect, type FormInstance, type FormRules`。
- 新增 `formRef` 与校验规则：`code` 提示“请输入角色编码”，`name` 提示“请输入角色名称”。
- `submit()` 首行改为 `if (!await formRef.value?.validate().catch(() => false)) return`。
- 抽屉主体改为：

```vue
      <ElForm ref="formRef" id="role-edit-form" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <ElFormItem label="角色编码" prop="code">
          <ElInput v-model="form.code" placeholder="例如 project-admin" />
        </ElFormItem>
        <ElFormItem label="角色名称" prop="name">
          <ElInput v-model="form.name" placeholder="请输入角色名称" />
        </ElFormItem>
        <ElFormItem label="描述" prop="description">
          <ElInput v-model="form.description" type="textarea" :rows="3" placeholder="补充角色的使用范围说明" />
        </ElFormItem>
        <ElFormItem label="权限" prop="selectedPermissionIds">
          <ElSelect v-model="selectedPermissionIds" multiple filterable collapse-tags :max-collapse-tags="3" placeholder="选择权限" style="width: 100%">
            <ElOption v-for="permission in permissionState" :key="permission.id" :value="permission.id" :label="`${permission.name}（${permission.code}）`" />
          </ElSelect>
        </ElFormItem>
      </ElForm>
```

- 移除 `.organization-form select` 样式。

- [ ] **Step 4: 运行测试确认通过**

Run: `cd frontend && npx vitest run src/modules/organization/pages/RoleManagePage.spec.ts && npm run typecheck`
Expected: PASS。

- [ ] **Step 5: Commit**

```bash
git add frontend/src/modules/organization/pages/RoleManagePage.vue frontend/src/modules/organization/pages/RoleManagePage.spec.ts
git commit -m "$(cat <<'EOF'
♻️ refactor(organization): 统一角色管理抽屉为 Element Plus 表单

角色抽屉改用 ElForm 内联校验与多选 ElSelect 权限选择器，
消除原生多选框样式割裂，与部门、人员抽屉保持一致。

Refs: docs/superpowers/plans/2026-12-17-organization-component-library.md Task 4
EOF
)"
```

---

### Task 5: 全量验证与视觉核验

**Files:**
- 无新增生产代码；如发现视觉偏差则微调对应 SCSS。

- [ ] **Step 1: 运行完整前端校验**

Run: `cd frontend && npm run typecheck && npm run test:unit && npm run build`
Expected: 类型检查通过、所有 Vitest 用例通过、Vite 构建成功。

- [ ] **Step 2: Playwright 视觉与交互核验**

确认本地 `localhost:11112` 服务状态；若当前页面连的是真实后端导致部门为空，用 Playwright 路由拦截 `/organization/departments`、`/organization/users`、`/organization/roles`、`/organization/permissions` 注入 `organization.fixture.ts` 的 Mock 数据，分别截取：
1. `/organization/departments`：展开三级部门树、悬停显示操作按钮、`ElTreeSelect` 展开的父级选择抽屉。
2. `/organization/users`：带表头的 `ElTable`、多选角色 `ElSelect` 与必填校验提示。
检查无横向溢出、无原生 `<select>` 残留、行悬停与操作按钮可点击，核验完成后清理临时截图脚本（不提交临时产物）。

- [ ] **Step 3: 检查工作区状态**

Run: `git status --short`
Expected: 除计划文档勾选状态外无未跟踪临时文件。

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElInputNumber, ElMessageBox, ElTreeSelect, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import type { DepartmentInput } from '../api'
import { buildDepartmentTree, collectDepartmentSubtreeIds, type DepartmentTreeNode } from '../department-tree'
import DepartmentTree from '../components/DepartmentTree.vue'
import { useOrganizationStore } from '../stores/organization.store'

interface ParentOption {
  value: string
  label: string
  disabled: boolean
  children: ParentOption[]
}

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

function toParentOption(node: DepartmentTreeNode): ParentOption {
  return {
    value: node.id,
    label: node.name,
    disabled: excludedParentIds.value.has(node.id),
    children: node.children.map(toParentOption),
  }
}

const parentOptions = computed(() => buildDepartmentTree(departmentState.value).map(toParentOption))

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

<template>
  <div class="organization-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">ORGANIZATION / DEPARTMENTS</p>
        <h1>组织管理</h1>
        <p>维护多级部门架构，部门决定人员与项目资源的归属边界。</p>
      </div>
      <ElButton data-testid="department-create" type="primary" :icon="Plus" :disabled="isCommandRefreshing" @click="openCreate()">新建部门</ElButton>
    </section>

    <section class="organization-toolbar" aria-label="组织数据操作">
      <span>部门目录受当前组织作用域控制</span>
      <ElButton link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">
        {{ isRefreshing ? '刷新中…' : '刷新目录' }}<span v-if="isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
      </ElButton>
    </section>

    <p v-if="errorMessage" class="organization-error" role="alert">
      {{ errorMessage }}
      <ElButton link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">重试</ElButton>
    </p>

    <section class="surface-panel" aria-labelledby="department-title">
      <div class="surface-panel__heading">
        <div>
          <p class="surface-panel__eyebrow">DEPARTMENTS</p>
          <h2 id="department-title">部门架构</h2>
        </div>
        <ElInput v-model="keyword" data-testid="department-search" class="panel-search" clearable placeholder="搜索部门名称" aria-label="搜索部门名称" />
      </div>
      <DepartmentTree :keyword="keyword" @create="openCreate" @edit="openEdit" @remove="remove" />
    </section>

    <ElDrawer v-model="showDialog" :title="editingId ? '编辑部门' : '新建部门'" size="min(100%, 28rem)" destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!isCommandRefreshing">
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
      <template #footer>
        <div class="organization-form__actions">
          <ElButton data-testid="department-submit" type="primary" :loading="isCommandRefreshing" @click="submit">保存</ElButton>
          <ElButton :disabled="isCommandRefreshing" @click="showDialog = false">取消</ElButton>
        </div>
      </template>
    </ElDrawer>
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

.organization-error {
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

.surface-panel {
  min-width: 0;
  padding: clamp(0.85rem, 2vw, 1.1rem);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.surface-panel__heading {
  display: flex;
  align-items: center;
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

.panel-search {
  width: 14rem;
}

.organization-form__actions {
  display: flex;
  justify-content: end;
  gap: 0.5rem;
}

@media (max-width: 40rem) {
  .page-heading,
  .organization-toolbar,
  .surface-panel__heading {
    align-items: stretch;
    flex-direction: column;
  }

  .panel-search {
    width: 100%;
  }
}
</style>

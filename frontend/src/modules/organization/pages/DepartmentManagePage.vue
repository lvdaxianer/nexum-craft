<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElInput, ElMessageBox } from 'element-plus'
import type { DepartmentInput } from '../api'
import DepartmentTree from '../components/DepartmentTree.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { departmentState, errorMessage, isCommandRefreshing, isRefreshing } = storeToRefs(store)
const showDialog = ref(false)
const editingId = ref<string | null>(null)
const form = ref<DepartmentInput>({ name: '', parentId: null, sortOrder: 0 })
onMounted(() => { void store.loadOrganization() })

function openCreate() {
  editingId.value = null
  form.value = { name: '', parentId: null, sortOrder: 0 }
  showDialog.value = true
}

function openEdit(id: string) {
  const department = store.getDepartmentById(id)
  if (!department) return
  editingId.value = id
  form.value = { name: department.name, parentId: department.parentId ?? null, sortOrder: 0 }
  showDialog.value = true
}

async function submit() {
  if (!form.value.name.trim()) {
    errorMessage.value = '部门名称不能为空。'
    return
  }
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
      <ElButton class="page-heading__action" :disabled="isCommandRefreshing" @click="openCreate">新建部门 <span aria-hidden="true">＋</span></ElButton>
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
      </div>
      <DepartmentTree @edit="openEdit" @remove="remove" />
    </section>

    <ElDrawer v-model="showDialog" :title="editingId ? '编辑部门' : '新建部门'" size="min(100%, 28rem)" destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!isCommandRefreshing">
      <form id="department-edit-form" class="organization-form" @submit.prevent="submit">
        <label>部门名称<ElInput v-model="form.name" /></label>
        <label>上级部门
          <select v-model="form.parentId">
            <option :value="null">无上级部门</option>
            <option v-for="department in departmentState" :key="department.id" :value="department.id" :disabled="department.id === editingId">{{ department.name }}</option>
          </select>
        </label>
        <label>排序值<ElInput v-model.number="form.sortOrder" type="number" /></label>
      </form>
      <template #footer>
        <div class="organization-form__actions">
          <ElButton type="primary" native-type="submit" form="department-edit-form" :loading="isCommandRefreshing">保存</ElButton>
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

.page-heading__action {
  min-height: 2.6rem;
  padding: 0 0.9rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.76rem;
  font-weight: 800;
}

.page-heading__action:hover {
  background: var(--color-accent-soft-strong);
  color: var(--color-accent);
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
  align-items: start;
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

.organization-form {
  display: grid;
  gap: 0.8rem;
}

.organization-form label {
  display: grid;
  gap: 0.35rem;
  color: var(--color-text-secondary);
  font-size: 0.72rem;
}

.organization-form select {
  min-height: 2.2rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-primary);
}

.organization-form__actions {
  display: flex;
  justify-content: end;
  gap: 0.5rem;
}

@media (max-width: 40rem) {
  .page-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .organization-toolbar {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElMessageBox, ElOption, ElSelect, type FormInstance, type FormRules } from 'element-plus'
import type { RoleInput } from '../api'
import RolePermissionPanel from '../components/RolePermissionPanel.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { errorMessage, isCommandRefreshing, isRefreshing, permissionState, roleState } = storeToRefs(store)
const showDialog = ref(false)
const editingId = ref<string | null>(null)
const formRef = ref<FormInstance>()
const form = ref<RoleInput>({ code: '', name: '', description: '' })
const selectedPermissionIds = ref<string[]>([])
const rules: FormRules<RoleInput> = {
  code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
}
onMounted(() => { void store.loadOrganization() })

function openCreate() {
  editingId.value = null
  form.value = { code: '', name: '', description: '' }
  selectedPermissionIds.value = []
  showDialog.value = true
}

function openConfigure(id: string) {
  const role = roleState.value.find((item) => item.id === id)
  if (!role) return
  editingId.value = id
  form.value = { code: role.code, name: role.name, description: '' }
  selectedPermissionIds.value = []
  showDialog.value = true
}

async function submit() {
  if (!await formRef.value?.validate().catch(() => false)) return
  const success = editingId.value
    ? await store.updateRole(editingId.value, form.value)
    : await store.createRole(form.value)
  if (!success) return
  if (editingId.value) await store.replaceRolePermissions(editingId.value, selectedPermissionIds.value)
  showDialog.value = false
}

async function remove() {
  if (!editingId.value) return
  try {
    await ElMessageBox.confirm('删除后角色会从活动目录隐藏，历史关联和审计记录会保留。', '确认删除角色？', { type: 'warning' })
    if (await store.deleteRole(editingId.value)) showDialog.value = false
  } catch {
    return
  }
}
</script>

<template>
  <div class="organization-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">ORGANIZATION / ROLES</p>
        <h1>角色管理</h1>
        <p>定义平台角色与权限矩阵，控制每个角色可访问的资源范围。</p>
      </div>
      <ElButton class="page-heading__action" :disabled="isCommandRefreshing" @click="openCreate">管理权限 <span aria-hidden="true">＋</span></ElButton>
    </section>

    <section class="organization-toolbar" aria-label="角色数据操作">
      <span>角色与权限受当前组织作用域控制</span>
      <ElButton link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">
        {{ isRefreshing ? '刷新中…' : '刷新目录' }}<span v-if="isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
      </ElButton>
    </section>

    <p v-if="errorMessage" class="organization-error" role="alert">
      {{ errorMessage }}
      <ElButton link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">重试</ElButton>
    </p>

    <section class="surface-panel" aria-labelledby="role-title">
      <div class="surface-panel__heading">
        <div>
          <p class="surface-panel__eyebrow">ROLE & PERMISSION</p>
          <h2 id="role-title">角色与权限</h2>
        </div>
      </div>
      <RolePermissionPanel @configure="openConfigure" />
    </section>

    <ElDrawer v-model="showDialog" :title="editingId ? '配置角色' : '新建角色'" size="min(100%, 36rem)" destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!isCommandRefreshing">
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
      <template #footer>
        <div class="organization-form__actions">
          <ElButton v-if="editingId" type="danger" plain :disabled="isCommandRefreshing" @click="remove">逻辑删除</ElButton>
          <span></span>
          <ElButton type="primary" :loading="isCommandRefreshing" @click="submit">保存</ElButton>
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

.organization-form__actions {
  display: grid;
  grid-template-columns: auto 1fr auto auto;
  align-items: center;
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

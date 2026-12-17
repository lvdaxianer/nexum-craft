<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import type { RoleInput } from '../api'
import RolePermissionPanel from '../components/RolePermissionPanel.vue'
import RolePermissionSelector from '../components/RolePermissionSelector.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { errorMessage, isCommandRefreshing, isRefreshing, permissionState, roleState } = storeToRefs(store)
const showDialog = ref(false)
const editingId = ref<string | null>(null)
const formRef = ref<FormInstance>()
const form = ref<RoleInput>({ code: '', name: '', description: '' })
const selectedPermissionIds = ref<string[]>([])
const isPermissionLoading = ref(false)
const permissionLoadFailed = ref(false)
const isPermissionBusy = computed(() => isPermissionLoading.value || isCommandRefreshing.value)
const isProtectedRole = computed(() => editingId.value !== null && roleState.value.find((role) => role.id === editingId.value)?.builtIn === true)
const rules: FormRules<RoleInput> = {
  code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
}
onMounted(() => { void store.loadOrganization() })

function openCreate() {
  editingId.value = null
  form.value = { code: '', name: '', description: '' }
  selectedPermissionIds.value = []
  permissionLoadFailed.value = false
  showDialog.value = true
}

async function openConfigure(id: string) {
  const role = roleState.value.find((item) => item.id === id)
  if (!role) return
  editingId.value = id
  form.value = { code: role.code, name: role.name, description: '' }
  selectedPermissionIds.value = []
  permissionLoadFailed.value = false
  showDialog.value = true
  isPermissionLoading.value = true
  const permissionIds = await store.loadRolePermissions(id)
  if (permissionIds) selectedPermissionIds.value = permissionIds
  else permissionLoadFailed.value = true
  isPermissionLoading.value = false
}

async function submit() {
  if (isPermissionBusy.value || permissionLoadFailed.value || isProtectedRole.value) return
  if (!await formRef.value?.validate().catch(() => false)) return
  const result = editingId.value
    ? await store.updateRole(editingId.value, form.value)
    : await store.createRole(form.value)
  if (!result) return
  const roleId = editingId.value ?? (typeof result === 'object' ? result.id : null)
  if (!roleId || !await store.replaceRolePermissions(roleId, selectedPermissionIds.value)) return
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
      <ElButton class="page-heading__action" data-testid="role-create" type="primary" :icon="Plus" :disabled="isCommandRefreshing" @click="openCreate">管理权限</ElButton>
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

    <ElDrawer v-model="showDialog" :title="editingId ? '配置角色' : '新建角色'" size="min(100%, 36rem)" destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!isPermissionBusy">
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
        <ElFormItem label="权限">
          <div v-if="isPermissionLoading" class="permission-loading" role="status">正在读取角色权限…</div>
          <p v-else-if="permissionLoadFailed" class="permission-load-error" role="alert">
            权限读取失败，请关闭后重试。{{ errorMessage }}
          </p>
          <p v-if="isProtectedRole" class="permission-protected" role="status">内置超级管理员角色受保护，拥有全部权限且不可修改。</p>
          <RolePermissionSelector v-else v-model="selectedPermissionIds" :permissions="permissionState" />
          <RolePermissionSelector v-if="isProtectedRole" v-model="selectedPermissionIds" :permissions="permissionState" disabled />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <div class="organization-form__actions">
          <ElButton v-if="editingId" type="danger" plain :disabled="isPermissionBusy" @click="remove">逻辑删除</ElButton>
          <span></span>
          <ElButton type="primary" :loading="isPermissionBusy" :disabled="permissionLoadFailed || isProtectedRole" @click="submit">保存</ElButton>
          <ElButton :disabled="isPermissionBusy" @click="showDialog = false">取消</ElButton>
        </div>
      </template>
    </ElDrawer>
  </div>
</template>

<style lang="scss" scoped>
.organization-page {
  display: grid;
  gap: 0.85rem;
}

.page-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
}

.page-heading__eyebrow,
.surface-panel__eyebrow {
  margin: 0 0 0.35rem;
  color: var(--color-accent);
  font-size: 0.67rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.page-heading h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 1.45rem;
  letter-spacing: -0.04em;
}

.page-heading p:last-child {
  max-width: 40rem;
  margin: 0.35rem 0 0;
  color: var(--color-text-secondary);
  font-size: 0.8rem;
  line-height: 1.5;
}

.organization-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding-bottom: 0.55rem;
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
  padding: 0.75rem 0.9rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.surface-panel__heading {
  display: flex;
  align-items: start;
  justify-content: space-between;
  gap: 1rem;
  margin-bottom: 0.6rem;
}

.surface-panel__heading h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.95rem;
  letter-spacing: -0.02em;
}

.organization-form__actions {
  display: grid;
  grid-template-columns: auto 1fr auto auto;
  align-items: center;
  gap: 0.5rem;
}

.permission-loading,
.permission-load-error {
  margin: 0;
  padding: 0.75rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.permission-protected {
  margin: 0;
  padding: 0.75rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-sm);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.72rem;
}

.permission-load-error {
  border-color: var(--color-danger-line);
  background: var(--color-danger-soft);
  color: var(--color-danger);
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

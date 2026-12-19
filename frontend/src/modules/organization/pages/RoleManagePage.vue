<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import type { RoleInput } from '../api'
import RolePermissionPanel from '../components/RolePermissionPanel.vue'
import RolePermissionSelector from '../components/RolePermissionSelector.vue'
import { useOrganizationStore } from '../stores/organization.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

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
  code: [{ required: true, message: t('org.roleCodeRequired'), trigger: 'blur' }],
  name: [{ required: true, message: t('org.roleNameRequired'), trigger: 'blur' }],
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
    await ElMessageBox.confirm(t('org.deleteRoleDesc'), t('org.deleteRoleTitle'), { type: 'warning' })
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
        <h1>{{ t('org.rolePageTitle') }}</h1>
        <p>{{ t('org.rolePageDesc') }}</p>
      </div>
      <ElButton class="page-heading__action" data-testid="role-create" type="primary" :icon="Plus" :disabled="isCommandRefreshing" @click="openCreate">{{ t('org.managePermission') }}</ElButton>
    </section>

    <section class="organization-toolbar" :aria-label="t('org.roleDataOpsAria')">
      <span>{{ t('org.roleScopeNote') }}</span>
      <ElButton link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">
        {{ isRefreshing ? t('common.refreshing') : t('org.refreshDir') }}<span v-if="isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
      </ElButton>
    </section>

    <p v-if="errorMessage" class="organization-error" role="alert">
      {{ errorMessage }}
      <ElButton link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">{{ t('common.retry') }}</ElButton>
    </p>

    <section class="surface-panel" aria-labelledby="role-title">
      <div class="surface-panel__heading">
        <div>
          <p class="surface-panel__eyebrow">ROLE & PERMISSION</p>
          <h2 id="role-title">{{ t('org.rolePanelTitle') }}</h2>
        </div>
      </div>
      <RolePermissionPanel @configure="openConfigure" />
    </section>

    <ElDrawer v-model="showDialog" :title="editingId ? t('org.configureRole') : t('org.newRole')" size="min(100%, 36rem)" destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!isPermissionBusy">
      <ElForm ref="formRef" id="role-edit-form" :model="form" :rules="rules" label-position="top" @submit.prevent="submit">
        <ElFormItem :label="t('org.roleCode')" prop="code">
          <ElInput v-model="form.code" :placeholder="t('org.roleCodePlaceholder')" />
        </ElFormItem>
        <ElFormItem :label="t('org.roleName')" prop="name">
          <ElInput v-model="form.name" :placeholder="t('org.roleNamePlaceholder')" />
        </ElFormItem>
        <ElFormItem :label="t('org.description')" prop="description">
          <ElInput v-model="form.description" type="textarea" :rows="3" :placeholder="t('org.roleDescPlaceholder')" />
        </ElFormItem>
        <ElFormItem :label="t('org.permissions')">
          <div v-if="isPermissionLoading" class="permission-loading" role="status">{{ t('org.permLoading') }}</div>
          <p v-else-if="permissionLoadFailed" class="permission-load-error" role="alert">
            {{ t('org.permLoadFailed') }}{{ errorMessage }}
          </p>
          <p v-if="isProtectedRole" class="permission-protected" role="status">{{ t('org.protectedRole') }}</p>
          <RolePermissionSelector v-else v-model="selectedPermissionIds" :permissions="permissionState" />
          <RolePermissionSelector v-if="isProtectedRole" v-model="selectedPermissionIds" :permissions="permissionState" disabled />
        </ElFormItem>
      </ElForm>
      <template #footer>
        <div class="organization-form__actions">
          <ElButton v-if="editingId" type="danger" plain :disabled="isPermissionBusy" @click="remove">{{ t('org.logicalDelete') }}</ElButton>
          <span></span>
          <ElButton type="primary" :loading="isPermissionBusy" :disabled="permissionLoadFailed || isProtectedRole" @click="submit">{{ t('common.save') }}</ElButton>
          <ElButton :disabled="isPermissionBusy" @click="showDialog = false">{{ t('common.cancel') }}</ElButton>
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

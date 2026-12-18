<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElDrawer, ElForm, ElFormItem, ElInput, ElMessageBox, ElOption, ElSelect, type FormInstance, type FormRules } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import type { OrganizationUser } from '../stores/organization.store'
import type { UserInput } from '../api'
import UserTable from '../components/UserTable.vue'
import { useOrganizationStore } from '../stores/organization.store'

const store = useOrganizationStore()
const { departmentState, errorMessage, isCommandRefreshing, isPermissionDenied, isRefreshing, isUsersRefreshing, roleState } = storeToRefs(store)
const showUserDialog = ref(false)
const editingUserId = ref<string | null>(null)
const keyword = ref('')
const formRef = ref<FormInstance>()
const form = ref<UserInput>({ username: '', password: '', displayName: '', departmentId: null, roleIds: [] })
const isEditing = computed(() => editingUserId.value !== null)
const passwordLengthRule = {
  validator: (_rule: unknown, value: string, callback: (error?: Error) => void) => {
    const length = Array.from(value ?? '').length
    if (length < 12 || length > 128) {
      callback(new Error('密码长度必须为 12-128 个字符'))
      return
    }
    callback()
  },
  trigger: 'blur',
}
const createRules: FormRules<UserInput> = {
  username: [{ required: true, message: '请输入登录名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    passwordLengthRule,
  ],
  displayName: [{ required: true, message: '请输入展示名称', trigger: 'blur' }],
}
const editRules: FormRules<UserInput> = {
  displayName: [{ required: true, message: '请输入展示名称', trigger: 'blur' }],
  password: [{ validator: (_rule, value, callback) => {
    if (!value) {
      callback()
      return
    }
    passwordLengthRule.validator(_rule, value, callback)
  }, trigger: 'blur' }],
}
onMounted(() => { void store.loadOrganization() })

function openCreateDialog() {
  editingUserId.value = null
  form.value = { username: '', password: '', displayName: '', departmentId: store.activeDepartmentId || null, roleIds: [] }
  errorMessage.value = ''
  showUserDialog.value = true
}

/**
 * 打开人员编辑抽屉并回填当前资料。
 *
 * @param user 当前人员
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
function openEditDialog(user: OrganizationUser) {
  editingUserId.value = user.id
  form.value = {
    username: user.username,
    password: '',
    displayName: user.name,
    departmentId: user.departmentId || null,
    roleIds: [...user.roleIds],
  }
  errorMessage.value = ''
  showUserDialog.value = true
}

async function submitUser() {
  if (!await formRef.value?.validate().catch(() => false)) return
  if (isEditing.value && editingUserId.value) {
    const { displayName, departmentId, roleIds, password } = form.value
    if (await store.updateUser(editingUserId.value, { displayName, departmentId, roleIds, password: password || undefined })) {
      showUserDialog.value = false
    }
    return
  }
  if (await store.createUser(form.value)) showUserDialog.value = false
}

async function handleStatusChange(userId: string, status: 'ENABLED' | 'DISABLED') {
  if (status === 'DISABLED') {
    try {
      await ElMessageBox.confirm('禁用后该用户的现有会话会被撤销。', '确认禁用用户？', { type: 'warning' })
    } catch {
      return
    }
  }
  await store.changeUserStatus(userId, status)
}

/**
 * 确认删除人员，并在请求完成前保持确认按钮加载状态。
 *
 * @param user 待删除人员
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
function handleDelete(user: OrganizationUser) {
  void ElMessageBox.confirm(
    `删除后“${user.name}”将退出人员目录并立即撤销全部会话，历史审计记录会保留。`,
    '确认删除用户？',
    {
      type: 'warning',
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      distinguishCancelAndClose: true,
      beforeClose: (action, instance, done) => {
        if (action !== 'confirm') {
          done()
          return
        }
        instance.confirmButtonLoading = true
        void store.deleteUser(user.id).then((success) => {
          if (success) {
            done()
          } else {
            instance.confirmButtonLoading = false
          }
        })
      },
    },
  ).catch(() => undefined)
}

</script>

<template>
  <div class="organization-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">ORGANIZATION / PEOPLE</p>
        <h1>人员管理</h1>
        <p>管理平台成员目录、部门归属与账号状态。</p>
      </div>
      <ElButton data-testid="user-create" type="primary" :icon="Plus" :disabled="isCommandRefreshing" @click="openCreateDialog">添加用户</ElButton>
    </section>

    <section class="organization-toolbar" aria-label="人员数据操作">
      <span>人员目录受当前组织作用域控制</span>
      <ElButton data-testid="organization-refresh" link type="primary" :disabled="isRefreshing || isUsersRefreshing" @click="store.loadOrganization()">
        {{ isRefreshing || isUsersRefreshing ? '刷新中…' : '刷新目录' }}<span v-if="isRefreshing || isUsersRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span>
      </ElButton>
    </section>

    <p v-if="errorMessage && !isPermissionDenied" class="organization-error" role="alert">
      {{ errorMessage }}
      <ElButton data-testid="organization-retry" link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">重试</ElButton>
    </p>

    <div v-if="isPermissionDenied" data-testid="organization-permission" class="permission-state" role="alert">
      <strong>暂无组织目录权限</strong>
      <span>{{ errorMessage }}</span>
      <ElButton data-testid="organization-retry" link type="primary" :disabled="isRefreshing" @click="store.loadOrganization()">重新检查权限</ElButton>
    </div>

    <section class="surface-panel" aria-labelledby="user-title">
      <div class="surface-panel__heading">
        <div>
          <p class="surface-panel__eyebrow">PEOPLE DIRECTORY</p>
          <h2 id="user-title">人员目录</h2>
        </div>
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
      </div>
      <p class="surface-panel__summary">
        <span>共 {{ store.activeUsers.length }} 位成员</span>
      </p>
      <UserTable v-if="!isPermissionDenied" :keyword="keyword" @status-change="handleStatusChange" @edit="openEditDialog" @delete="handleDelete" @clear-keyword="keyword = ''" />
      <div v-else class="permission-state permission-state--panel" role="status">
        <span>人员目录暂不可见，请联系平台管理员。</span>
      </div>
    </section>

    <ElDrawer v-model="showUserDialog" :title="isEditing ? '编辑用户' : '添加用户'" size="min(100%, 36rem)" destroy-on-close :close-on-click-modal="false" :close-on-press-escape="!isCommandRefreshing">
      <ElForm ref="formRef" id="create-user-form" :model="form" :rules="isEditing ? editRules : createRules" label-position="top" @submit.prevent="submitUser">
        <ElFormItem label="登录名" prop="username">
          <ElInput v-model="form.username" :disabled="isEditing" autocomplete="off" placeholder="请输入登录账号" />
        </ElFormItem>
        <ElFormItem :label="isEditing ? '重置密码（可选）' : '初始密码'" prop="password">
          <ElInput v-model="form.password" type="password" show-password autocomplete="new-password" :placeholder="isEditing ? '留空表示不修改密码' : '请输入初始密码'" />
        </ElFormItem>
        <ElFormItem label="展示名称" prop="displayName">
          <ElInput v-model="form.displayName" placeholder="请输入成员展示名称" />
        </ElFormItem>
        <ElFormItem label="所属部门" prop="departmentId">
          <ElSelect v-model="form.departmentId" clearable placeholder="未分配部门" style="width: 100%">
            <ElOption v-for="department in departmentState" :key="department.id" :value="department.id" :label="department.name" />
          </ElSelect>
        </ElFormItem>
        <ElFormItem label="初始角色" prop="roleIds">
          <ElSelect v-model="form.roleIds" multiple filterable collapse-tags :max-collapse-tags="2" placeholder="请选择初始角色" style="width: 100%">
            <ElOption v-for="role in roleState" :key="role.id" :value="role.id" :label="role.name" />
          </ElSelect>
        </ElFormItem>
      </ElForm>
      <template #footer>
        <div class="organization-form__actions">
          <ElButton data-testid="user-submit" type="primary" :loading="isCommandRefreshing" @click="submitUser">保存</ElButton>
          <ElButton :disabled="isCommandRefreshing" @click="showUserDialog = false">取消</ElButton>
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

.organization-error,
.permission-state {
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

.permission-state strong {
  color: var(--color-text-primary);
}

.permission-state--panel {
  min-height: 8rem;
  place-content: center;
  border-color: var(--color-border);
  background: var(--color-fill-subtle);
  color: var(--color-text-muted);
  text-align: center;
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
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
}

.surface-panel__heading h2 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.95rem;
  letter-spacing: -0.02em;
}

.surface-panel__summary {
  display: flex;
  justify-content: flex-end;
  margin: 0.55rem 0 0.35rem;
  color: var(--color-text-muted);
  font-size: 0.72rem;
}

.user-toolbar {
  display: flex;
  align-items: center;
  gap: 0.5rem;
}

.user-toolbar :deep(.el-select) {
  width: 10.5rem;
}

.user-toolbar :deep(.el-input) {
  width: 12rem;
}

.organization-form__actions {
  display: flex;
  justify-content: end;
  gap: 0.5rem;
}

@media (max-width: 56rem) {
  .surface-panel__heading {
    align-items: stretch;
    flex-direction: column;
  }

  .user-toolbar {
    flex-wrap: wrap;
  }
}

@media (max-width: 40rem) {
  .page-heading,
  .organization-toolbar {
    align-items: stretch;
    flex-direction: column;
  }

  .user-toolbar :deep(.el-select),
  .user-toolbar :deep(.el-input) {
    width: 100%;
  }
}
</style>

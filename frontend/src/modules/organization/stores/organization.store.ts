import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { ApiError } from '@/api'
import { createPageResult, DEFAULT_PAGE, mergePageItems, type PageResult } from '@/api/pagination'
import {
  assignOrganizationUserRole,
  changeOrganizationUserStatus,
  createDepartment,
  createOrganizationUser,
  createRole,
  deleteDepartment,
  deleteRole,
  getDepartments,
  getOrganizationPermissions,
  getOrganizationRoles,
  getOrganizationUsers,
  getRolePermissions,
  replaceRolePermissions,
  updateDepartment,
  updateRole,
  updateOrganizationUser,
  deleteOrganizationUser,
  type DepartmentInput,
  type PermissionRecord,
  type RoleInput,
  type UserInput,
  type UpdateUserInput,
} from '../api'
import { translate } from '@/i18n'

const DEPARTMENT_PAGE_SIZE = 50
const USER_PAGE_SIZE = 3
const ROLE_PAGE_SIZE = 4

export interface Department {
  id: string
  name: string
  parentId?: string | null
  leadName: string
  memberCount: number
  children: string[]
}

export interface OrganizationUser {
  id: string
  name: string
  username: string
  email: string
  departmentId: string
  departmentName: string
  roleName: string
  roleIds: string[]
  status: 'active' | 'disabled'
  lastActive: string
}

export interface OrganizationRole {
  id: string
  code: string
  name: string
  builtIn?: boolean
  scope: string
  permissionCount: number
  memberCount: number
  accent: string
}

interface OrganizationResponse {
  departments: PageResult<Department>
  roles: PageResult<OrganizationRole>
  permissions: PageResult<PermissionRecord>
}

interface OrganizationStateRefs {
  departmentState: { value: Department[] }
  roleState: { value: OrganizationRole[] }
  departmentPage: { value: PageResult<Department> }
  rolePage: { value: PageResult<OrganizationRole> }
}

/**
 * 将未知异常转换为组织页的用户提示。
 *
 * @param error API 异常
 * @returns 用户可读错误信息
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function getErrorMessage(error: unknown) {
  return error instanceof Error ? error.message : translate('org.loadFailed')
}

/**
 * 并行读取部门和角色分页数据。
 *
 * @returns 组织接口聚合结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
async function fetchOrganizationData(): Promise<OrganizationResponse> {
  const [departments, roles, permissions] = await Promise.all([
    getDepartments(DEFAULT_PAGE, DEPARTMENT_PAGE_SIZE),
    getOrganizationRoles(DEFAULT_PAGE, ROLE_PAGE_SIZE),
    getOrganizationPermissions(),
  ])
  return { departments, roles, permissions }
}

/**
 * 将部门与角色响应合并到页面状态。
 *
 * @param data 组织接口聚合结果
 * @param state 组织状态引用
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function applyOrganizationData(data: OrganizationResponse, state: OrganizationStateRefs) {
  state.departmentState.value = mergePageItems(state.departmentState.value, data.departments.items)
  state.roleState.value = mergePageItems(state.roleState.value, data.roles.items)
  state.departmentPage.value = data.departments
  state.rolePage.value = data.roles
}

/**
 * 应用人员分页响应，保留未变化行的对象引用。
 *
 * @param result 人员分页结果
 * @param userState 人员状态引用
 * @param userPage 人员分页引用
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function applyUserData(result: PageResult<OrganizationUser>, userState: { value: OrganizationUser[] }, userPage: { value: PageResult<OrganizationUser> }) {
  userState.value = mergePageItems(userState.value, result.items)
  userPage.value = result
}

export const useOrganizationStore = defineStore('organization', () => {
  const departmentState = shallowRef<Department[]>([])
  const userState = shallowRef<OrganizationUser[]>([])
  const roleState = shallowRef<OrganizationRole[]>([])
  const permissionState = shallowRef<PermissionRecord[]>([])
  const activeDepartmentId = shallowRef('')
  const isAllDepartmentsSelected = shallowRef(false)
  const userPage = shallowRef<PageResult<OrganizationUser>>(createPageResult(userState.value, DEFAULT_PAGE, USER_PAGE_SIZE))
  const departmentPage = shallowRef<PageResult<Department>>(createPageResult(departmentState.value, DEFAULT_PAGE, DEPARTMENT_PAGE_SIZE))
  const rolePage = shallowRef<PageResult<OrganizationRole>>(createPageResult(roleState.value, DEFAULT_PAGE, ROLE_PAGE_SIZE))
  const isRefreshing = shallowRef(false)
  const isUsersRefreshing = shallowRef(false)
  const isCommandRefreshing = shallowRef(false)
  const isPermissionDenied = shallowRef(false)
  const errorMessage = shallowRef('')
  const activeDepartment = computed(() => departmentState.value.find((item) => item.id === activeDepartmentId.value))
  const activeUsers = computed(() => userState.value)
  let userRequestSequence = 0
  let organizationRequestSequence = 0
  let commandSequence = 0

  /**
   * 读取部门树中的一个节点。
   *
   * @param id 部门标识
   * @returns 部门或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function getDepartmentById(id: string) {
    return departmentState.value.find((department) => department.id === id)
  }

  /**
   * 选择部门并从第一页加载对应人员。
   *
   * @param id 部门标识
   * @returns void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function selectDepartment(id: string) {
    if (!getDepartmentById(id)) return
    isAllDepartmentsSelected.value = false
    activeDepartmentId.value = id
    void loadUsers(DEFAULT_PAGE)
  }

  function clearDepartmentFilter() {
    if (!activeDepartmentId.value && isAllDepartmentsSelected.value) return
    isAllDepartmentsSelected.value = true
    activeDepartmentId.value = ''
    void loadUsers(DEFAULT_PAGE)
  }

  /**
   * 按部门和页码刷新人员目录，忽略已经过期的响应。
   *
   * @param page 目标页码
   * @returns 是否刷新成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function loadUsers(page = userPage.value.page): Promise<boolean> {
    const currentSequence = ++userRequestSequence
    isUsersRefreshing.value = true
    errorMessage.value = ''
    isPermissionDenied.value = false
    try {
      const result = await getOrganizationUsers(activeDepartmentId.value || undefined, page, USER_PAGE_SIZE)
      if (currentSequence !== userRequestSequence) return false
      applyUserData(result, userState, userPage)
      return true
    } catch (error) {
      if (currentSequence !== userRequestSequence) return false
      errorMessage.value = getErrorMessage(error)
      isPermissionDenied.value = error instanceof ApiError && error.status === 403
      return false
    } finally {
      if (currentSequence === userRequestSequence) isUsersRefreshing.value = false
    }
  }

  /**
   * 刷新部门、角色和当前人员目录。
   *
   * @returns 是否刷新成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function loadOrganization(): Promise<boolean> {
    if (isRefreshing.value) return false
    const currentSequence = ++organizationRequestSequence
    const userSequenceAtStart = userRequestSequence
    isRefreshing.value = true
    errorMessage.value = ''
    try {
      const { departments, roles, permissions } = await fetchOrganizationData()
      if (currentSequence !== organizationRequestSequence) return false
      applyOrganizationData({ departments, roles, permissions }, { departmentState, roleState, departmentPage, rolePage })
      permissionState.value = permissions.items
      if (!isAllDepartmentsSelected.value && !getDepartmentById(activeDepartmentId.value)) {
        activeDepartmentId.value = departments.items[0]?.id ?? ''
      }
      if (userSequenceAtStart !== userRequestSequence) return !errorMessage.value
      return await loadUsers()
    } catch (error) {
      if (currentSequence === organizationRequestSequence) errorMessage.value = getErrorMessage(error)
      return false
    } finally {
      if (currentSequence === organizationRequestSequence) isRefreshing.value = false
    }
  }

  async function runCommand<T>(action: () => Promise<T>) {
    const sequence = ++commandSequence
    isCommandRefreshing.value = true
    errorMessage.value = ''
    try {
      await action()
      if (sequence !== commandSequence) return false
      await loadOrganization()
      return true
    } catch (error) {
      if (sequence === commandSequence) errorMessage.value = getErrorMessage(error)
      return false
    } finally {
      if (sequence === commandSequence) isCommandRefreshing.value = false
    }
  }

  function createDepartmentCommand(input: DepartmentInput) {
    return runCommand(() => createDepartment(input))
  }

  function updateDepartmentCommand(id: string, input: DepartmentInput) {
    return runCommand(() => updateDepartment(id, input))
  }

  function deleteDepartmentCommand(id: string) {
    return runCommand(() => deleteDepartment(id))
  }

  function createRoleCommand(input: RoleInput) {
    let createdRole: OrganizationRole | null = null
    return runCommand(async () => {
      createdRole = await createRole(input)
    }).then((success) => success ? createdRole : null)
  }

  function updateRoleCommand(id: string, input: RoleInput) {
    return runCommand(() => updateRole(id, input))
  }

  function deleteRoleCommand(id: string) {
    return runCommand(() => deleteRole(id))
  }

  function createUserCommand(input: UserInput) {
    return runCommand(() => createOrganizationUser(input))
  }

  /**
   * 更新人员资料并刷新目录。
   *
   * @param id 用户主键
   * @param input 更新字段
   * @returns 命令是否成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-17
   */
  function updateUserCommand(id: string, input: UpdateUserInput) {
    return runCommand(() => updateOrganizationUser(id, input))
  }

  /**
   * 删除人员并刷新目录。
   *
   * @param id 用户主键
   * @returns 命令是否成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-17
   */
  function deleteUserCommand(id: string) {
    return runCommand(() => deleteOrganizationUser(id))
  }

  function changeUserStatusCommand(id: string, status: 'ENABLED' | 'DISABLED') {
    return runCommand(() => changeOrganizationUserStatus(id, status))
  }

  function assignUserRoleCommand(userId: string, roleId: string) {
    return runCommand(() => assignOrganizationUserRole(userId, roleId))
  }

  function replaceRolePermissionsCommand(roleId: string, permissionIds: string[]) {
    return runCommand(() => replaceRolePermissions(roleId, permissionIds))
  }

  async function loadRolePermissions(roleId: string): Promise<string[] | null> {
    errorMessage.value = ''
    try {
      return (await getRolePermissions(roleId)).permissionIds
    } catch (error) {
      errorMessage.value = getErrorMessage(error)
      isPermissionDenied.value = error instanceof ApiError && error.status === 403
      return null
    }
  }

  return {
    activeDepartment,
    activeDepartmentId,
    activeUsers,
    assignUserRole: assignUserRoleCommand,
    changeUserStatus: changeUserStatusCommand,
    clearDepartmentFilter,
    createDepartment: createDepartmentCommand,
    createRole: createRoleCommand,
    createUser: createUserCommand,
    deleteDepartment: deleteDepartmentCommand,
    deleteRole: deleteRoleCommand,
    deleteUser: deleteUserCommand,
    departmentPage,
    departmentState,
    errorMessage,
    getDepartmentById,
    isPermissionDenied,
    isRefreshing,
    isUsersRefreshing,
    isCommandRefreshing,
    loadOrganization,
    loadRolePermissions,
    loadUsers,
    permissionState,
    rolePage,
    roleState,
    replaceRolePermissions: replaceRolePermissionsCommand,
    selectDepartment,
    updateDepartment: updateDepartmentCommand,
    updateRole: updateRoleCommand,
    updateUser: updateUserCommand,
    userPage,
    userState,
  }
})

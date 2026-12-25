import { apiClient } from '@/api'
import { encryptPasswordWithCurrentKey } from '@/api/password-crypto'
import type { PageResult } from '@/api/pagination'
import type { Department, OrganizationRole, OrganizationUser } from './stores/organization.store'
import { translate } from '@/i18n'

interface BackendDepartment {
  id: string
  name: string
  parentId: string | null
  sortOrder: number
  leadName: string
  memberCount: number
  children: string[]
}

interface BackendOrganizationUser {
  id: string
  name: string
  username: string
  email?: string | null
  departmentId: string | null
  departmentName: string
  roleName: string
  roleNames: string[]
  roleIds?: string[]
  status: 'active' | 'disabled'
  lastActive: string
}

interface BackendOrganizationRole {
  id: string
  code: string
  name: string
  description: string
  builtIn: boolean
  scope: string
  permissionCount: number
  memberCount: number
  accent: string
}

export interface DepartmentInput {
  parentId?: string | null
  name: string
  sortOrder: number
}

export interface RoleInput {
  code: string
  name: string
  description?: string
}

export interface UserInput {
  username: string
  password: string
  displayName: string
  email: string
  departmentId?: string | null
  roleIds?: string[]
}

export interface UpdateUserInput {
  displayName: string
  email: string
  departmentId?: string | null
  roleIds?: string[]
  password?: string
}

export type PermissionType = 'MENU' | 'ACTION'

export interface PermissionRecord {
  id: string
  code: string
  name: string
  description: string
  type: PermissionType
  route: string
  groupCode: string
  groupName: string
}

interface BackendPermissionRecord extends Omit<PermissionRecord, 'id'> {
  id: string
}

export interface RolePermissionResponse {
  roleId: string
  permissionIds: string[]
}

/**
 * 转换分页响应中的每一条后端数据。
 * @param response 后端分页响应
 * @param normalize 单项转换函数
 * @return 页面分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function normalizePage<TBackend, TPage>(response: PageResult<TBackend>, normalize: (item: TBackend) => TPage): PageResult<TPage> {
  return { ...response, items: response.items.map(normalize) }
}

/**
 * 将后端部门分页响应归一化为页面部门模型。
 * @param response 后端部门分页响应
 * @return 页面部门分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function normalizeDepartmentPage(response: PageResult<BackendDepartment>): PageResult<Department> {
  return normalizePage(response, (department) => ({
    id: String(department.id),
    name: department.name,
    parentId: department.parentId ? String(department.parentId) : null,
    leadName: department.leadName,
    memberCount: department.memberCount,
    children: department.children.map(String),
  }))
}

/**
 * 将后端人员分页响应归一化为页面人员模型。
 * @param response 后端人员分页响应
 * @return 页面人员分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function normalizeOrganizationUserPage(response: PageResult<BackendOrganizationUser>): PageResult<OrganizationUser> {
  return normalizePage(response, (user) => ({
    id: String(user.id),
    name: user.name,
    username: user.username,
  email: user.email ?? '',
    departmentId: user.departmentId ? String(user.departmentId) : '',
    departmentName: user.departmentName,
    roleName: user.roleName,
    roleIds: (user.roleIds ?? []).map(String),
    status: user.status,
    lastActive: user.lastActive,
  }))
}

/**
 * 将后端角色分页响应归一化为页面角色模型。
 * @param response 后端角色分页响应
 * @return 页面角色分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function normalizeOrganizationRolePage(response: PageResult<BackendOrganizationRole>): PageResult<OrganizationRole> {
  return normalizePage(response, (role) => ({
    id: String(role.id),
    code: role.code,
    name: role.name,
    builtIn: role.builtIn,
    scope: role.scope || (role.builtIn ? translate('org.scopePlatform') : translate('org.scopeOrg')),
    permissionCount: role.permissionCount,
    memberCount: role.memberCount,
    accent: role.accent || (role.builtIn ? '#6ee7b7' : '#93c5fd'),
  }))
}

function normalizeDepartment(response: BackendDepartment): Department {
  return normalizeDepartmentPage({ ...emptyPage(response), items: [response] }).items[0]
}

function normalizeRole(response: BackendOrganizationRole): OrganizationRole {
  return normalizeOrganizationRolePage({ ...emptyPage(response), items: [response] }).items[0]
}

function emptyPage<T>(item: T): PageResult<T> {
  return { items: [item], page: 1, pageSize: 1, total: 1, totalPages: 1 }
}

/**
 * 查询部门树分页数据。
 *
 * @param page 页码
 * @param pageSize 页大小
 * @returns 部门分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getDepartments(page: number, pageSize: number) {
  return apiClient
    .get<PageResult<BackendDepartment>>('/organization/departments', { query: { page, pageSize } })
    .then(normalizeDepartmentPage)
}

/**
 * 查询指定部门下的人员分页。
 *
 * @param departmentId 部门标识
 * @param page 页码
 * @param pageSize 页大小
 * @returns 人员分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getOrganizationUsers(departmentId: string | undefined, page: number, pageSize: number) {
  return apiClient
    .get<PageResult<BackendOrganizationUser>>('/organization/users', { query: { departmentId, page, pageSize } })
    .then(normalizeOrganizationUserPage)
}

/**
 * 查询角色分页数据。
 *
 * @param page 页码
 * @param pageSize 页大小
 * @returns 角色分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getOrganizationRoles(page: number, pageSize: number) {
  return apiClient
    .get<PageResult<BackendOrganizationRole>>('/organization/roles', { query: { page, pageSize } })
    .then(normalizeOrganizationRolePage)
}

/** 创建部门。 */
export function createDepartment(input: DepartmentInput) {
  return apiClient.post<BackendDepartment, DepartmentInput>('/admin/departments', input).then(normalizeDepartment)
}

/** 更新部门。 */
export function updateDepartment(id: string, input: DepartmentInput) {
  return apiClient.put<BackendDepartment, DepartmentInput>(`/admin/departments/${encodeURIComponent(id)}`, input).then(normalizeDepartment)
}

/** 逻辑删除部门。 */
export function deleteDepartment(id: string) {
  return apiClient.delete<null>(`/admin/departments/${encodeURIComponent(id)}`).then(() => undefined)
}

/** 创建角色。 */
export function createRole(input: RoleInput) {
  return apiClient.post<BackendOrganizationRole, RoleInput>('/admin/roles', input).then(normalizeRole)
}

/** 更新角色。 */
export function updateRole(id: string, input: RoleInput) {
  return apiClient.put<BackendOrganizationRole, RoleInput>(`/admin/roles/${encodeURIComponent(id)}`, input).then(normalizeRole)
}

/** 逻辑删除角色。 */
export function deleteRole(id: string) {
  return apiClient.delete<null>(`/admin/roles/${encodeURIComponent(id)}`).then(() => undefined)
}

/** 创建用户。 */
export function createOrganizationUser(input: UserInput) {
  return encryptPasswordWithCurrentKey(input.password)
    .then((password) => apiClient.post<BackendOrganizationUser>('/admin/users', { ...input, password }))
    .then((user) => normalizeOrganizationUserPage({ ...emptyPage(user), items: [user] }).items[0])
}

/**
 * 更新用户资料。
 *
 * @param id 用户主键
 * @param input 更新字段
 * @returns 更新后的用户
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
export function updateOrganizationUser(id: string, input: UpdateUserInput) {
  const rawPassword = input.password
  const encryptedPassword = rawPassword
    ? encryptPasswordWithCurrentKey(rawPassword)
    : Promise.resolve(undefined)
  return encryptedPassword
    .then((password) => apiClient.put<BackendOrganizationUser>(
      `/admin/users/${encodeURIComponent(id)}`,
      password ? { ...input, password } : { ...input },
    ))
    .then((user) => normalizeOrganizationUserPage({ ...emptyPage(user), items: [user] }).items[0])
}

/**
 * 逻辑删除用户。
 *
 * @param id 用户主键
 * @returns 删除请求完成状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
export function deleteOrganizationUser(id: string) {
  return apiClient.delete<null>(`/admin/users/${encodeURIComponent(id)}`).then(() => undefined)
}

/** 更新用户状态。 */
export function changeOrganizationUserStatus(id: string, status: 'ENABLED' | 'DISABLED') {
  return apiClient.patch<BackendOrganizationUser, { status: 'ENABLED' | 'DISABLED' }>(`/admin/users/${encodeURIComponent(id)}/status`, { status }).then((user) => normalizeOrganizationUserPage({ ...emptyPage(user), items: [user] }).items[0])
}

/** 为用户分配角色。 */
export function assignOrganizationUserRole(userId: string, roleId: string) {
  return apiClient.put<BackendOrganizationUser>(`/admin/users/${encodeURIComponent(userId)}/roles/${encodeURIComponent(roleId)}`).then((user) => normalizeOrganizationUserPage({ ...emptyPage(user), items: [user] }).items[0])
}

/** 替换角色权限。 */
export function replaceRolePermissions(roleId: string, permissionIds: string[]) {
  return apiClient.put<{ roleId: string; permissionIds: string[] }, { permissionIds: string[] }>(`/admin/roles/${encodeURIComponent(roleId)}/permissions`, { permissionIds })
}

/** 查询权限目录。 */
export function getOrganizationPermissions(page = 1, pageSize = 100) {
  return apiClient
    .get<PageResult<BackendPermissionRecord>>('/organization/permissions', { query: { page, pageSize } })
    .then((response) => normalizePage(response, (permission) => ({ ...permission, id: String(permission.id) })))
}

/** 查询角色已绑定的权限主键。 */
export function getRolePermissions(roleId: string) {
  return apiClient
    .get<{ roleId: string; permissionIds: string[] }>(`/organization/roles/${encodeURIComponent(roleId)}/permissions`)
    .then((response): RolePermissionResponse => ({ roleId: String(response.roleId), permissionIds: response.permissionIds.map(String) }))
}

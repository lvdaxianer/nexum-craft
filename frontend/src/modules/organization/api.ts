import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { Department, OrganizationRole, OrganizationUser } from './stores/organization.store'

interface BackendDepartment {
  id: number
  name: string
  parentId: number | null
  sortOrder: number
  leadName: string
  memberCount: number
  children: number[]
}

interface BackendOrganizationUser {
  id: number
  name: string
  username: string
  departmentId: number
  departmentName: string
  roleName: string
  roleNames: string[]
  status: 'active' | 'disabled'
  lastActive: string
}

interface BackendOrganizationRole {
  id: number
  code: string
  name: string
  description: string
  builtIn: boolean
  scope: string
  permissionCount: number
  memberCount: number
  accent: string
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
    departmentId: String(user.departmentId),
    departmentName: user.departmentName,
    roleName: user.roleName,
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
    name: role.name,
    scope: role.scope,
    permissionCount: role.permissionCount,
    memberCount: role.memberCount,
    accent: role.accent,
  }))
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
export function getOrganizationUsers(departmentId: string, page: number, pageSize: number) {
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

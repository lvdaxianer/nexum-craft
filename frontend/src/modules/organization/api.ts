import { apiClient } from '@/api'
import type { PageResult } from '@/api/pagination'
import type { Department, OrganizationRole, OrganizationUser } from './stores/organization.store'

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
  return apiClient.get<PageResult<Department>>('/organization/departments', { query: { page, pageSize } })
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
  return apiClient.get<PageResult<OrganizationUser>>('/organization/users', { query: { departmentId, page, pageSize } })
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
  return apiClient.get<PageResult<OrganizationRole>>('/organization/roles', { query: { page, pageSize } })
}

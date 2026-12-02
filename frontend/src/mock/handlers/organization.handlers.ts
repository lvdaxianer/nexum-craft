import type { ApiRequest } from '@/api/client'
import { paginate } from './pagination'
import type { MockDatabase, MockRoute } from './core.handlers'

const DEPARTMENTS_PATH = /^\/organization\/departments$/
const USERS_PATH = /^\/organization\/users$/
const ROLES_PATH = /^\/organization\/roles$/

/**
 * 收集部门及所有后代部门标识。
 *
 * @param departmentId 部门标识
 * @param database Mock 数据库
 * @param collected 已收集的标识
 * @returns 部门作用域标识集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function collectDepartmentScope(departmentId: string, database: MockDatabase, collected = new Set<string>()) {
  if (collected.has(departmentId)) return collected
  collected.add(departmentId)
  const department = database.departments.find((item) => item.id === departmentId)
  department?.children.forEach((childId) => collectDepartmentScope(childId, database, collected))
  return collected
}

/**
 * 按部门筛选人员并返回分页结果。
 *
 * @param request 人员查询请求
 * @param database Mock 数据库
 * @returns 人员分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function handleUsers(request: ApiRequest, database: MockDatabase) {
  const departmentId = String(request.query?.departmentId ?? '')
  const scope = departmentId ? collectDepartmentScope(departmentId, database) : undefined
  const users = scope ? database.organizationUsers.filter((user) => scope.has(user.departmentId)) : database.organizationUsers
  return paginate(users, request)
}

/**
 * 创建组织与权限分页接口处理器。
 *
 * @returns 组织 Mock 路由
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function createOrganizationHandlers(): MockRoute[] {
  return [
    { method: 'GET', pattern: DEPARTMENTS_PATH, handler: (_request: ApiRequest, database) => paginate(database.departments, _request) },
    { method: 'GET', pattern: USERS_PATH, handler: handleUsers },
    { method: 'GET', pattern: ROLES_PATH, handler: (_request: ApiRequest, database) => paginate(database.roles, _request) },
  ]
}

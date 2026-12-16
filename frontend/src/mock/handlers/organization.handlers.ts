import { ApiError, type ApiRequest } from '@/api/client'
import { paginate } from './pagination'
import type { MockDatabase, MockRoute } from './core.handlers'

const DEPARTMENTS_PATH = /^\/organization\/departments$/
const USERS_PATH = /^\/organization\/users$/
const ROLES_PATH = /^\/organization\/roles$/
const PERMISSIONS_PATH = /^\/organization\/permissions$/
const ADMIN_DEPARTMENT_PATH = /^\/admin\/departments(?:\/([^/]+))?$/
const ADMIN_ROLE_PATH = /^\/admin\/roles(?:\/([^/]+))?$/
const ADMIN_USER_PATH = /^\/admin\/users(?:\/([^/]+)\/status|\/([^/]+)\/roles\/([^/]+))?$/

const permissions = [
  { id: 'permission-user-manage', code: 'platform:user:manage', name: '用户管理', description: '组织管理' },
  { id: 'permission-project-read', code: 'project:read', name: '项目读取', description: '读取项目' },
]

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

function nextId(prefix: string, items: unknown[]) {
  return `${prefix}-${items.length + 1}`
}

function handleDepartmentCommand(request: ApiRequest, database: MockDatabase) {
  const id = request.path.match(ADMIN_DEPARTMENT_PATH)?.[1]
  const body = request.body as { parentId?: string | null; name: string; sortOrder: number }
  if (request.method === 'POST') {
    const department = { id: nextId('dept', database.departments), name: body.name, parentId: body.parentId ?? null, leadName: '', memberCount: 0, children: [] }
    database.departments.push(department)
    return department
  }
  const department = database.departments.find((item) => item.id === id)
  if (!department) throw new ApiError(404, 'NOT_FOUND', '部门不存在')
  if (request.method === 'DELETE') {
    if (department.children.length || database.organizationUsers.some((user) => user.departmentId === department.id)) throw new ApiError(409, 'ORGANIZATION_DELETE_BLOCKED', '组织资源仍有关联数据，无法删除')
    database.departments = database.departments.filter((item) => item.id !== id)
    return null
  }
  department.name = body.name
  department.parentId = body.parentId ?? null
  return department
}

function handleRoleCommand(request: ApiRequest, database: MockDatabase) {
  const id = request.path.match(ADMIN_ROLE_PATH)?.[1]
  const body = request.body as { code: string; name: string; description?: string }
  if (request.method === 'POST') {
    const role = { id: nextId('role', database.roles), code: body.code, name: body.name, scope: '组织级', permissionCount: 0, memberCount: 0, accent: '#6ee7b7' }
    database.roles.push(role)
    return role
  }
  const role = database.roles.find((item) => item.id === id)
  if (!role) throw new ApiError(404, 'NOT_FOUND', '角色不存在')
  if (request.method === 'DELETE') {
    if (role.code === 'platform-admin' || role.memberCount > 0) throw new ApiError(409, 'ORGANIZATION_DELETE_BLOCKED', '角色仍有关联数据，无法删除')
    database.roles = database.roles.filter((item) => item.id !== id)
    return null
  }
  role.code = body.code
  role.name = body.name
  return role
}

function handleUserCommand(request: ApiRequest, database: MockDatabase) {
  const match = request.path.match(ADMIN_USER_PATH)
  const userId = match?.[1] ?? match?.[2]
  const roleId = match?.[3]
  if (request.method === 'POST') {
    const body = request.body as { username: string; displayName: string; departmentId?: string; roleIds?: string[] }
    const user = { id: nextId('user', database.organizationUsers), name: body.displayName, username: body.username, departmentId: body.departmentId ?? '', departmentName: '', roleName: '', status: 'active' as const, lastActive: '刚刚' }
    database.organizationUsers.push(user)
    return user
  }
  const user = database.organizationUsers.find((item) => item.id === userId)
  if (!user) throw new ApiError(404, 'NOT_FOUND', '用户不存在')
  if (roleId) return user
  const body = request.body as { status: 'ENABLED' | 'DISABLED' }
  user.status = body.status === 'ENABLED' ? 'active' : 'disabled'
  return user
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
    { method: 'GET', pattern: PERMISSIONS_PATH, handler: (_request: ApiRequest) => paginate(permissions, _request) },
    { method: 'POST', pattern: ADMIN_DEPARTMENT_PATH, handler: handleDepartmentCommand },
    { method: 'PUT', pattern: ADMIN_DEPARTMENT_PATH, handler: handleDepartmentCommand },
    { method: 'DELETE', pattern: ADMIN_DEPARTMENT_PATH, handler: handleDepartmentCommand },
    { method: 'POST', pattern: ADMIN_ROLE_PATH, handler: handleRoleCommand },
    { method: 'PUT', pattern: ADMIN_ROLE_PATH, handler: handleRoleCommand },
    { method: 'DELETE', pattern: ADMIN_ROLE_PATH, handler: handleRoleCommand },
    { method: 'POST', pattern: ADMIN_USER_PATH, handler: handleUserCommand },
    { method: 'PATCH', pattern: ADMIN_USER_PATH, handler: handleUserCommand },
    { method: 'PUT', pattern: ADMIN_USER_PATH, handler: handleUserCommand },
  ]
}

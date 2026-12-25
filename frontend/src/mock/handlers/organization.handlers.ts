import { ApiError, type ApiRequest } from '@/api/client'
import { paginate } from './pagination'
import type { MockDatabase, MockRoute } from './core.handlers'
import type { OrganizationUser } from '@/modules/organization/stores/organization.store'

const DEPARTMENTS_PATH = /^\/organization\/departments$/
const USERS_PATH = /^\/organization\/users$/
const ROLES_PATH = /^\/organization\/roles$/
const PERMISSIONS_PATH = /^\/organization\/permissions$/
const ROLE_PERMISSIONS_PATH = /^\/organization\/roles\/([^/]+)\/permissions$/
const ADMIN_DEPARTMENT_PATH = /^\/admin\/departments(?:\/([^/]+))?$/
const ADMIN_ROLE_PATH = /^\/admin\/roles(?:\/([^/]+))?$/
const ADMIN_ROLE_PERMISSIONS_PATH = /^\/admin\/roles\/([^/]+)\/permissions$/
const ADMIN_USER_PATH = /^\/admin\/users(?:\/([^/]+)\/status|\/([^/]+)\/roles\/([^/]+))?$/
const ADMIN_USER_ID_PATH = /^\/admin\/users\/([^/]+)$/

const permissions = [
  { id: 'permission-menu-dashboard', code: 'menu:dashboard', name: '工作台', description: '', type: 'MENU' as const, route: '/', groupCode: 'platform', groupName: '工作空间' },
  { id: 'permission-menu-projects', code: 'menu:projects', name: '项目', description: '', type: 'MENU' as const, route: '/projects', groupCode: 'platform', groupName: '工作空间' },
  { id: 'permission-menu-sessions', code: 'menu:sessions', name: '会话', description: '', type: 'MENU' as const, route: '/sessions', groupCode: 'platform', groupName: '工作空间' },
  { id: 'permission-menu-departments', code: 'menu:organization:departments', name: '部门架构', description: '', type: 'MENU' as const, route: '/organization/departments', groupCode: 'organization', groupName: '组织管理' },
  { id: 'permission-menu-users', code: 'menu:organization:users', name: '人员管理', description: '', type: 'MENU' as const, route: '/organization/users', groupCode: 'organization', groupName: '组织管理' },
  { id: 'permission-menu-roles', code: 'menu:organization:roles', name: '角色管理', description: '', type: 'MENU' as const, route: '/organization/roles', groupCode: 'organization', groupName: '组织管理' },
  { id: 'permission-menu-skills', code: 'menu:marketplace:skill', name: 'Skill 广场', description: '', type: 'MENU' as const, route: '/marketplace/skill', groupCode: 'marketplace', groupName: '资源广场' },
  { id: 'permission-menu-mcp', code: 'menu:marketplace:mcp', name: 'MCP 广场', description: '', type: 'MENU' as const, route: '/marketplace/mcp', groupCode: 'marketplace', groupName: '资源广场' },
  { id: 'permission-menu-models', code: 'menu:marketplace:model', name: '模型广场', description: '', type: 'MENU' as const, route: '/marketplace/model', groupCode: 'marketplace', groupName: '资源广场' },
  { id: 'permission-menu-prompts', code: 'menu:marketplace:prompt', name: 'Prompt 广场', description: '', type: 'MENU' as const, route: '/marketplace/prompt', groupCode: 'marketplace', groupName: '资源广场' },
  { id: 'permission-menu-scenario-templates', code: 'menu:marketplace:scenario-template', name: '场景模板', description: '', type: 'MENU' as const, route: '/marketplace/scenario-template', groupCode: 'marketplace', groupName: '资源广场' },
  { id: 'permission-menu-audit-logs', code: 'menu:audit:logs', name: '操作记录', description: '', type: 'MENU' as const, route: '/audit', groupCode: 'audit', groupName: '审计记录' },
  { id: 'permission-menu-token-usage', code: 'menu:audit:token-usage', name: 'Token 排行榜', description: '', type: 'MENU' as const, route: '/audit/token-usage', groupCode: 'audit', groupName: '审计记录' },
  { id: 'permission-menu-settings', code: 'menu:settings', name: '平台设置', description: '', type: 'MENU' as const, route: '/settings', groupCode: 'root', groupName: '独立入口' },
  { id: 'permission-user-manage', code: 'platform:user:manage', name: '用户管理', description: '组织管理', type: 'ACTION' as const, route: '', groupCode: '', groupName: '' },
  { id: 'permission-project-read', code: 'project:read', name: '项目读取', description: '读取项目', type: 'ACTION' as const, route: '', groupCode: '', groupName: '' },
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

function refreshUserRelations(user: OrganizationUser, database: MockDatabase) {
  user.departmentName = database.departments.find((item) => item.id === user.departmentId)?.name ?? ''
  user.roleName = database.roles.find((item) => item.id === user.roleIds[0])?.name ?? ''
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
    const role = { id: nextId('role', database.roles), code: body.code, name: body.name, builtIn: false, scope: '组织级', permissionCount: 0, memberCount: 0, accent: '#6ee7b7' }
    database.roles.push(role)
    database.rolePermissions[role.id] = []
    return role
  }
  const role = database.roles.find((item) => item.id === id)
  if (!role) throw new ApiError(404, 'NOT_FOUND', '角色不存在')
  if (role.builtIn && request.method !== 'DELETE') throw new ApiError(409, 'ORGANIZATION_BUILT_IN_IMMUTABLE', '内置角色及其权限不可修改')
  if (request.method === 'DELETE') {
    if (role.code === 'platform-admin' || role.memberCount > 0) throw new ApiError(409, 'ORGANIZATION_DELETE_BLOCKED', '角色仍有关联数据，无法删除')
    database.roles = database.roles.filter((item) => item.id !== id)
    delete database.rolePermissions[id ?? '']
    return null
  }
  role.code = body.code
  role.name = body.name
  return role
}

function handleRolePermissionCommand(request: ApiRequest, database: MockDatabase) {
  const roleId = request.path.match(ADMIN_ROLE_PERMISSIONS_PATH)?.[1] ?? ''
  const role = database.roles.find((item) => item.id === roleId)
  if (!role) throw new ApiError(404, 'NOT_FOUND', '角色不存在')
  if (role.builtIn) throw new ApiError(409, 'ORGANIZATION_BUILT_IN_IMMUTABLE', '内置角色及其权限不可修改')
  const body = request.body as { permissionIds?: string[] }
  const permissionIds = [...new Set((body.permissionIds ?? []).filter((id) => permissions.some((permission) => permission.id === id)))]
  database.rolePermissions[roleId] = permissionIds
  role.permissionCount = permissionIds.length
  return { roleId, permissionIds }
}

function handleRolePermissions(request: ApiRequest, database: MockDatabase) {
  const roleId = request.path.match(ROLE_PERMISSIONS_PATH)?.[1] ?? ''
  if (!database.roles.some((role) => role.id === roleId)) throw new ApiError(404, 'NOT_FOUND', '角色不存在')
  return { roleId, permissionIds: [...(database.rolePermissions[roleId] ?? [])] }
}

function handleUserCommand(request: ApiRequest, database: MockDatabase) {
  const match = request.path.match(ADMIN_USER_PATH)
  const userId = request.path.match(ADMIN_USER_ID_PATH)?.[1] ?? match?.[1] ?? match?.[2]
  const roleId = match?.[3]
  if (request.method === 'POST') {
    const body = request.body as { username: string; displayName: string; email?: string; departmentId?: string; roleIds?: string[] }
    const roleIds = [...new Set(body.roleIds ?? [])]
    const user = { id: nextId('user', database.organizationUsers), name: body.displayName, username: body.username, email: body.email ?? '', departmentId: body.departmentId ?? '', departmentName: '', roleName: '', roleIds, status: 'active' as const, lastActive: '刚刚' }
    refreshUserRelations(user, database)
    database.organizationUsers.push(user)
    return user
  }
  const user = database.organizationUsers.find((item) => item.id === userId)
  if (!user) throw new ApiError(404, 'NOT_FOUND', '用户不存在')
  if (request.method === 'DELETE') {
    if (user.username === 'admin') throw new ApiError(409, 'ORGANIZATION_BUILT_IN_PROTECTED', '内置平台管理员不可删除')
    database.organizationUsers = database.organizationUsers.filter((item) => item.id !== userId)
    return null
  }
  if (request.method === 'PUT' && !roleId) {
    const body = request.body as { displayName: string; email?: string; departmentId?: string | null; roleIds?: string[] }
    user.name = body.displayName
    user.email = body.email ?? ''
    user.departmentId = body.departmentId ?? ''
    user.roleIds = [...new Set(body.roleIds ?? [])]
    refreshUserRelations(user, database)
    return user
  }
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
    { method: 'GET', pattern: ROLE_PERMISSIONS_PATH, handler: handleRolePermissions },
    { method: 'POST', pattern: ADMIN_DEPARTMENT_PATH, handler: handleDepartmentCommand },
    { method: 'PUT', pattern: ADMIN_DEPARTMENT_PATH, handler: handleDepartmentCommand },
    { method: 'DELETE', pattern: ADMIN_DEPARTMENT_PATH, handler: handleDepartmentCommand },
    { method: 'POST', pattern: ADMIN_ROLE_PATH, handler: handleRoleCommand },
    { method: 'PUT', pattern: ADMIN_ROLE_PATH, handler: handleRoleCommand },
    { method: 'DELETE', pattern: ADMIN_ROLE_PATH, handler: handleRoleCommand },
    { method: 'PUT', pattern: ADMIN_ROLE_PERMISSIONS_PATH, handler: handleRolePermissionCommand },
    { method: 'POST', pattern: ADMIN_USER_PATH, handler: handleUserCommand },
    { method: 'PATCH', pattern: ADMIN_USER_PATH, handler: handleUserCommand },
    { method: 'PUT', pattern: ADMIN_USER_PATH, handler: handleUserCommand },
    { method: 'PUT', pattern: ADMIN_USER_ID_PATH, handler: handleUserCommand },
    { method: 'DELETE', pattern: ADMIN_USER_ID_PATH, handler: handleUserCommand },
  ]
}

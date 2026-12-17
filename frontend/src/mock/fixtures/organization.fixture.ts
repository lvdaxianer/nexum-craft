import type { Department, OrganizationRole, OrganizationUser } from '@/modules/organization/stores/organization.store'

export const organizationDepartmentFixtures: Department[] = [
  { id: 'dept-lvdaxianer', name: 'lvdaxianer', leadName: '平台管理员', memberCount: 2, children: [] },
]

export const organizationUserFixtures: OrganizationUser[] = [
  { id: 'user-001', name: '平台管理员', username: 'admin', departmentId: 'dept-lvdaxianer', departmentName: 'lvdaxianer', roleName: '平台管理员', status: 'active', lastActive: '刚刚' },
  { id: 'user-002', name: '开发者', username: 'developer', departmentId: 'dept-lvdaxianer', departmentName: 'lvdaxianer', roleName: '开发者', status: 'active', lastActive: '刚刚' },
]

export const organizationRoleFixtures: OrganizationRole[] = [
  { id: 'role-admin', code: 'platform-admin', name: '平台管理员', builtIn: true, scope: '平台级', permissionCount: 15, memberCount: 1, accent: '#6ee7b7' },
  { id: 'role-development', code: 'development', name: '开发者', scope: '组织级', permissionCount: 3, memberCount: 1, accent: '#93c5fd' },
]

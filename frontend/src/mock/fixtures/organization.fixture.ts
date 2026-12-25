import type { Department, OrganizationRole, OrganizationUser } from '@/modules/organization/stores/organization.store'

export const organizationDepartmentFixtures: Department[] = [
  { id: 'dept-lvdaxianer', name: 'lvdaxianer', leadName: '平台管理员', memberCount: 1, children: [] },
]

export const organizationUserFixtures: OrganizationUser[] = [
  { id: 'user-001', name: '平台管理员', username: 'admin', email: 'admin@example.com', departmentId: 'dept-lvdaxianer', departmentName: 'lvdaxianer', roleName: '平台管理员', roleIds: ['role-admin'], status: 'active', lastActive: '刚刚' },
]

export const organizationRoleFixtures: OrganizationRole[] = [
  { id: 'role-admin', code: 'platform-admin', name: '平台管理员', builtIn: true, scope: '平台级', permissionCount: 15, memberCount: 1, accent: '#6ee7b7' },
]

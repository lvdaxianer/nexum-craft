import type { Department, OrganizationRole, OrganizationUser } from '@/modules/organization/stores/organization.store'

export const organizationDepartmentFixtures: Department[] = [
  { id: 'dept-rd', name: '研发中心', leadName: '周明', memberCount: 28, children: ['dept-frontend', 'dept-backend', 'dept-test'] },
  { id: 'dept-frontend', name: '前端组', leadName: '陈曦', memberCount: 8, children: [] },
  { id: 'dept-backend', name: '后端组', leadName: '周明', memberCount: 14, children: ['dept-payment'] },
  { id: 'dept-payment', name: '支付小组', leadName: '唐宁', memberCount: 5, children: [] },
  { id: 'dept-test', name: '测试组', leadName: '叶青', memberCount: 6, children: [] },
  { id: 'dept-product', name: '产品中心', leadName: '林夏', memberCount: 10, children: [] },
]

export const organizationUserFixtures: OrganizationUser[] = [
  { id: 'user-001', name: '林墨', username: 'admin', departmentId: 'dept-rd', departmentName: '研发中心', roleName: '平台管理员', status: 'active', lastActive: '刚刚' },
  { id: 'user-002', name: '陈曦', username: 'chenxi', departmentId: 'dept-frontend', departmentName: '前端组', roleName: '项目管理员', status: 'active', lastActive: '8 分钟前' },
  { id: 'user-003', name: '唐宁', username: 'tangning', departmentId: 'dept-payment', departmentName: '支付小组', roleName: '开发成员', status: 'active', lastActive: '1 小时前' },
  { id: 'user-004', name: '叶青', username: 'yeqing', departmentId: 'dept-test', departmentName: '测试组', roleName: '只读成员', status: 'disabled', lastActive: '3 天前' },
]

export const organizationRoleFixtures: OrganizationRole[] = [
  { id: 'role-admin', code: 'platform-admin', name: '平台管理员', builtIn: true, scope: '组织级', permissionCount: 24, memberCount: 2, accent: '#6ee7b7' },
  { id: 'role-project-admin', code: 'project-admin', name: '项目管理员', scope: '项目级', permissionCount: 16, memberCount: 8, accent: '#93c5fd' },
  { id: 'role-developer', code: 'developer', name: '开发成员', scope: '工作区级', permissionCount: 11, memberCount: 32, accent: '#f9a8d4' },
  { id: 'role-viewer', code: 'viewer', name: '只读成员', scope: '工作区级', permissionCount: 5, memberCount: 12, accent: '#c4b5fd' },
]

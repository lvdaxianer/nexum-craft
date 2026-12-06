import { describe, expect, it } from 'vitest'
import { normalizeDepartmentPage, normalizeOrganizationRolePage, normalizeOrganizationUserPage } from './api'

describe('organization API contract normalization', () => {
    it('normalizes backend identifiers before data enters page state', () => {
    const departments = normalizeDepartmentPage({
      items: [{ id: '10', name: '研发中心', parentId: null, sortOrder: 1, leadName: '周明', memberCount: 2, children: ['11'] }],
      page: 1,
      pageSize: 50,
      total: 1,
      totalPages: 1,
    })
    const users = normalizeOrganizationUserPage({
      items: [{ id: '20', name: '林墨', username: 'admin', departmentId: '10', departmentName: '研发中心', roleName: '平台管理员', roleNames: ['平台管理员'], status: 'active', lastActive: '' }],
      page: 1,
      pageSize: 3,
      total: 1,
      totalPages: 1,
    })
    const roles = normalizeOrganizationRolePage({
      items: [{ id: '30', code: 'platform:admin', name: '平台管理员', description: '平台角色', builtIn: true, scope: '平台级', permissionCount: 2, memberCount: 1, accent: '#6ee7b7' }],
      page: 1,
      pageSize: 4,
      total: 1,
      totalPages: 1,
    })

    expect(departments.items[0]).toMatchObject({ id: '10', children: ['11'] })
    expect(users.items[0]).toMatchObject({ id: '20', departmentId: '10' })
    expect(roles.items[0]).toMatchObject({ id: '30' })
  })
})

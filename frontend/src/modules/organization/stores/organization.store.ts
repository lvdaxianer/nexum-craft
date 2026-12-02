import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'

export interface Department {
  id: string
  name: string
  leadName: string
  memberCount: number
  children: string[]
}

export interface OrganizationUser {
  id: string
  name: string
  username: string
  departmentId: string
  departmentName: string
  roleName: string
  status: 'active' | 'disabled'
  lastActive: string
}

export interface OrganizationRole {
  id: string
  name: string
  scope: string
  permissionCount: number
  memberCount: number
  accent: string
}

const departments: Department[] = [
  { id: 'dept-rd', name: '研发中心', leadName: '周明', memberCount: 28, children: ['dept-frontend', 'dept-backend', 'dept-test'] },
  { id: 'dept-frontend', name: '前端组', leadName: '陈曦', memberCount: 8, children: [] },
  { id: 'dept-backend', name: '后端组', leadName: '周明', memberCount: 14, children: ['dept-payment'] },
  { id: 'dept-payment', name: '支付小组', leadName: '唐宁', memberCount: 5, children: [] },
  { id: 'dept-test', name: '测试组', leadName: '叶青', memberCount: 6, children: [] },
  { id: 'dept-product', name: '产品中心', leadName: '林夏', memberCount: 10, children: [] },
]

const users: OrganizationUser[] = [
  { id: 'user-001', name: '林墨', username: 'admin', departmentId: 'dept-rd', departmentName: '研发中心', roleName: '平台管理员', status: 'active', lastActive: '刚刚' },
  { id: 'user-002', name: '陈曦', username: 'chenxi', departmentId: 'dept-frontend', departmentName: '前端组', roleName: '项目管理员', status: 'active', lastActive: '8 分钟前' },
  { id: 'user-003', name: '唐宁', username: 'tangning', departmentId: 'dept-payment', departmentName: '支付小组', roleName: '开发成员', status: 'active', lastActive: '1 小时前' },
  { id: 'user-004', name: '叶青', username: 'yeqing', departmentId: 'dept-test', departmentName: '测试组', roleName: '只读成员', status: 'disabled', lastActive: '3 天前' },
]

const roles: OrganizationRole[] = [
  { id: 'role-admin', name: '平台管理员', scope: '组织级', permissionCount: 24, memberCount: 2, accent: '#6ee7b7' },
  { id: 'role-project-admin', name: '项目管理员', scope: '项目级', permissionCount: 16, memberCount: 8, accent: '#93c5fd' },
  { id: 'role-developer', name: '开发成员', scope: '工作区级', permissionCount: 11, memberCount: 32, accent: '#f9a8d4' },
  { id: 'role-viewer', name: '只读成员', scope: '工作区级', permissionCount: 5, memberCount: 12, accent: '#c4b5fd' },
]

export const useOrganizationStore = defineStore('organization', () => {
  const departmentState = shallowRef(departments)
  const userState = shallowRef(users)
  const roleState = shallowRef(roles)
  const activeDepartmentId = shallowRef('dept-rd')
  const activeDepartment = computed(() => departmentState.value.find((item) => item.id === activeDepartmentId.value))
  const activeUsers = computed(() =>
    userState.value.filter((user) => user.departmentId === activeDepartmentId.value || activeDepartment.value?.children.includes(user.departmentId)),
  )

  function selectDepartment(id: string) {
    activeDepartmentId.value = id
  }

  function getDepartmentById(id: string) {
    return departmentState.value.find((department) => department.id === id)
  }

  return {
    activeDepartment,
    activeDepartmentId,
    activeUsers,
    departmentState,
    getDepartmentById,
    roleState,
    selectDepartment,
    userState,
  }
})

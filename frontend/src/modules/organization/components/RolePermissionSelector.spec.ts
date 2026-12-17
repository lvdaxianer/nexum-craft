import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import RolePermissionSelector from './RolePermissionSelector.vue'

const permissions = [
  {
    id: 'permission-dashboard',
    code: 'menu:dashboard',
    name: '工作台',
    description: '',
    type: 'MENU' as const,
    route: '/',
    groupCode: 'platform',
    groupName: '工作空间',
  },
  {
    id: 'permission-projects',
    code: 'menu:projects',
    name: '项目',
    description: '',
    type: 'MENU' as const,
    route: '/projects',
    groupCode: 'platform',
    groupName: '工作空间',
  },
  {
    id: 'permission-project-read',
    code: 'project:read',
    name: '项目读取',
    description: '读取项目',
    type: 'ACTION' as const,
    route: '',
    groupCode: '',
    groupName: '',
  },
]

describe('RolePermissionSelector', () => {
  it('submits only leaf permission ids when the menu tree is selected', async () => {
    const wrapper = mount(RolePermissionSelector, {
      props: { modelValue: [], permissions },
    })

    wrapper.findComponent({ name: 'ElTree' }).vm.setCheckedKeys(['permission-dashboard', 'permission-projects'])
    await wrapper.get('[data-testid="role-action-permissions"] .el-checkbox__original').setValue(true)

    const updates = wrapper.emitted('update:modelValue') ?? []
    expect(updates.at(-1)?.[0]).toEqual(['permission-dashboard', 'permission-projects', 'permission-project-read'])
    expect(updates.at(-1)?.[0]).not.toContain('menu-group:platform')
  })

  it('separates action permissions from the menu tree', () => {
    const wrapper = mount(RolePermissionSelector, {
      props: { modelValue: ['permission-project-read'], permissions },
    })

    expect(wrapper.get('[data-testid="role-permission-tree"]').text()).toContain('工作空间')
    expect(wrapper.get('[data-testid="role-action-permissions"]').text()).toContain('项目读取')
    expect(wrapper.get('[data-testid="role-permission-tree"]').text()).not.toContain('项目读取')
  })

  it('highlights matched text and shows an empty hint when nothing matches', async () => {
    const wrapper = mount(RolePermissionSelector, {
      props: { modelValue: [], permissions },
    })

    await wrapper.get('input[aria-label="搜索菜单权限"]').setValue('项目')
    await new Promise((resolve) => setTimeout(resolve, 250))
    expect(wrapper.findAll('.permission-node__match').length).toBeGreaterThan(0)
    expect(wrapper.get('[data-testid="role-permission-tree"]').text()).toContain('项目')
    expect(wrapper.get('[data-testid="role-permission-tree"]').text()).not.toContain('工作台')
    expect(wrapper.find('[data-testid="role-permission-search-empty"]').exists()).toBe(false)

    await wrapper.get('input[aria-label="搜索菜单权限"]').setValue('不存在的菜单')
    await new Promise((resolve) => setTimeout(resolve, 250))
    expect(wrapper.get('[data-testid="role-permission-search-empty"]').text()).toContain('不存在的菜单')
  })
})

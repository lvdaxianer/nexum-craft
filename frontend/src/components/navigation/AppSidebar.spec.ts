import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { afterEach, describe, expect, it } from 'vitest'
import { RouterLinkStub } from '@vue/test-utils'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { ALL_MENU_PERMISSION_CODES } from '@/modules/auth/menu-permissions'
import AppSidebar from './AppSidebar.vue'

function mountSidebar(permissionCodes = ALL_MENU_PERMISSION_CODES, roleCodes: string[] = []) {
  const pinia = createPinia()
  const authStore = useAuthStore(pinia)
  authStore.currentUser = {
    id: 'user-sidebar',
    name: '侧边栏用户',
    username: 'sidebar-user',
    roleName: '测试角色',
    departmentName: '',
    roleCodes,
    permissionCodes: [...permissionCodes],
  }
  return mount(AppSidebar, {
    props: { open: true },
    global: { plugins: [pinia], stubs: { RouterLink: RouterLinkStub } },
  })
}

describe('AppSidebar', () => {
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('keeps a narrow rail and opens a clickable flyout child menu from a group', async () => {
    const wrapper = mountSidebar()

    expect(wrapper.classes()).toContain('app-sidebar')
    expect(wrapper.classes()).not.toContain('app-sidebar--collapsed')
    expect(wrapper.find('.nav-item__icon').exists()).toBe(true)
    const groupButton = wrapper.get('[aria-label="组织管理菜单"]')
    expect(groupButton.attributes('aria-expanded')).toBe('false')

    await groupButton.trigger('click')

    expect(groupButton.attributes('aria-expanded')).toBe('true')
    const links = wrapper.findAllComponents(RouterLinkStub).filter((link) => link.classes().includes('nav-flyout__link'))
    expect(links.map((link) => link.text())).toEqual(['部门架构', '人员管理', '角色管理'])
    expect(links.map((link) => link.props('to'))).toEqual([
      '/organization/departments',
      '/organization/users',
      '/organization/roles',
    ])
    expect(wrapper.find('.nav-group__children').exists()).toBe(false)
  })

  it('can collapse a navigation section', async () => {
    const wrapper = mountSidebar()

    const sectionButton = wrapper.get('button')
    expect(sectionButton.attributes('aria-expanded')).toBe('true')

    await sectionButton.trigger('click')

    expect(sectionButton.attributes('aria-expanded')).toBe('false')
  })

  it('keeps projects as a single top-level entry without a workspaces submenu', () => {
    const wrapper = mountSidebar()

    const projectLink = wrapper.findAllComponents(RouterLinkStub).find((link) => link.text().includes('项目'))
    expect(projectLink?.props('to')).toBe('/projects')
    expect(wrapper.text()).not.toContain('项目列表')
  })

  it('exposes token ranking under the audit records submenu', async () => {
    const wrapper = mountSidebar()

    await wrapper.get('[aria-label="审计记录菜单"]').trigger('click')
    const tokenLink = wrapper.findAllComponents(RouterLinkStub).find((link) => link.text().includes('Token 排行榜'))
    expect(tokenLink?.props('to')).toBe('/audit/token-usage')
  })

  it('exposes session mode as an independent top-level entry', () => {
    const wrapper = mountSidebar()

    const sessionLink = wrapper.findAllComponents(RouterLinkStub).find((link) => link.text().includes('会话'))
    expect(sessionLink?.props('to')).toBe('/sessions')
  })

  it('shows only leaf menu entries granted to the current user', () => {
    const wrapper = mountSidebar(['menu:projects'])

    expect(wrapper.findAllComponents(RouterLinkStub).some((link) => link.props('to') === '/projects')).toBe(true)
    expect(wrapper.text()).not.toContain('工作台')
    expect(wrapper.text()).not.toContain('组织管理')
    expect(wrapper.text()).not.toContain('资源广场')
  })

  it('keeps a parent group only when at least one leaf menu is granted', async () => {
    const wrapper = mountSidebar(['menu:organization:users'])

    expect(wrapper.text()).toContain('组织管理')
    expect(wrapper.text()).not.toContain('资源广场')
    await wrapper.get('[aria-label="组织管理菜单"]').trigger('click')
    const childLabels = wrapper.findAllComponents(RouterLinkStub).map((link) => link.text())
    expect(childLabels).toContain('人员管理')
    expect(childLabels).not.toContain('部门架构')
    expect(childLabels).not.toContain('角色管理')
  })

  it('shows every menu to the stable platform-admin role', () => {
    const wrapper = mountSidebar([], ['platform-admin'])

    expect(wrapper.findAllComponents(RouterLinkStub).some((link) => link.props('to') === '/settings')).toBe(true)
    expect(wrapper.text()).toContain('组织管理')
    expect(wrapper.text()).toContain('资源广场')
  })
})

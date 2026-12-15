import { mount } from '@vue/test-utils'
import { afterEach, describe, expect, it } from 'vitest'
import { RouterLinkStub } from '@vue/test-utils'
import AppSidebar from './AppSidebar.vue'

describe('AppSidebar', () => {
  afterEach(() => {
    document.body.innerHTML = ''
  })

  it('starts collapsed and opens a clickable child menu from a collapsed group', async () => {
    const wrapper = mount(AppSidebar, {
      props: { open: true },
      global: { stubs: { RouterLink: RouterLinkStub } },
    })

    expect(wrapper.classes()).toContain('app-sidebar--collapsed')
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

    await wrapper.get('[aria-label="展开导航"]').trigger('click')
    expect(wrapper.classes()).not.toContain('app-sidebar--collapsed')
  })

  it('can collapse a navigation section', async () => {
    const wrapper = mount(AppSidebar, {
      props: { open: true },
      global: {
        stubs: { RouterLink: RouterLinkStub },
      },
    })

    const sectionButton = wrapper.get('button')
    expect(sectionButton.attributes('aria-expanded')).toBe('true')

    await sectionButton.trigger('click')

    expect(sectionButton.attributes('aria-expanded')).toBe('false')
  })

  it('keeps projects as a single top-level entry without a workspaces submenu', () => {
    const wrapper = mount(AppSidebar, {
      props: { open: true },
      global: {
        stubs: { RouterLink: RouterLinkStub },
      },
    })

    const projectLink = wrapper.findAllComponents(RouterLinkStub).find((link) => link.text().includes('项目'))
    expect(projectLink?.props('to')).toBe('/projects')
    expect(wrapper.text()).not.toContain('项目列表')
  })

  it('exposes token ranking under the audit records submenu', () => {
    const wrapper = mount(AppSidebar, {
      props: { open: true },
      global: {
        stubs: { RouterLink: RouterLinkStub },
      },
    })

    const tokenLink = wrapper.findAllComponents(RouterLinkStub).find((link) => link.text().includes('Token 排行榜'))
    expect(tokenLink?.props('to')).toBe('/audit/token-usage')
  })

  it('exposes session mode as an independent top-level entry', () => {
    const wrapper = mount(AppSidebar, {
      props: { open: true },
      global: { stubs: { RouterLink: RouterLinkStub } },
    })

    const sessionLink = wrapper.findAllComponents(RouterLinkStub).find((link) => link.text().includes('会话'))
    expect(sessionLink?.props('to')).toBe('/sessions')
  })
})

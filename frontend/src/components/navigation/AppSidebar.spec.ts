import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { RouterLinkStub } from '@vue/test-utils'
import AppSidebar from './AppSidebar.vue'

describe('AppSidebar', () => {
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
})

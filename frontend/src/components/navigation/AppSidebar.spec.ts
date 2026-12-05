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

  it('nests workspaces under the projects group', () => {
    const wrapper = mount(AppSidebar, {
      props: { open: true },
      global: {
        stubs: { RouterLink: RouterLinkStub },
      },
    })

    const group = wrapper.get('.nav-group')
    expect(group.get('.nav-group__toggle').text()).toContain('项目')
    const childPaths = group.findAllComponents(RouterLinkStub).map((link: { props: (key: string) => unknown }) => link.props('to'))
    expect(childPaths).toEqual(['/projects', '/workspaces'])
  })
})

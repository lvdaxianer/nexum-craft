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
})

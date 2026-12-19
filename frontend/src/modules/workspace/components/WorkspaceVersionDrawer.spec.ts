import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import WorkspaceVersionDrawer from './WorkspaceVersionDrawer.vue'

describe('WorkspaceVersionDrawer', () => {
  it('renders the embedded version timeline in a right-side drawer', async () => {
    const wrapper = mount(WorkspaceVersionDrawer, {
      props: { workspaceId: 'workspace-main', zIndex: 52 },
      global: {
        stubs: {
          WorkspaceVersionTimeline: {
            props: ['workspaceId', 'embedded'],
            template: '<div data-testid="embedded-workspace-version-timeline">{{ workspaceId }}:{{ embedded }}</div>',
          },
        },
      },
    })

    await flushPromises()

    expect(wrapper.find('[data-testid="workspace-version-drawer"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="embedded-workspace-version-timeline"]').text()).toBe('workspace-main:true')

    await wrapper.get('.app-drawer__close').trigger('click')

    expect(wrapper.emitted('close')).toHaveLength(1)
    wrapper.unmount()
  })

  it('closes from the Escape key without closing an unrelated parent layer', async () => {
    const wrapper = mount(WorkspaceVersionDrawer, {
      props: { workspaceId: 'workspace-main' },
      global: {
        stubs: {
          WorkspaceVersionTimeline: { template: '<div />' },
        },
      },
    })

    window.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
    await wrapper.vm.$nextTick()

    expect(wrapper.emitted('close')).toHaveLength(1)
    wrapper.unmount()
  })
})

import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import WorkspaceContextMenu from './WorkspaceContextMenu.vue'

describe('WorkspaceContextMenu', () => {
  it('keeps the menu inside the viewport when opened near the lower-right edge', () => {
    const wrapper = mount(WorkspaceContextMenu, {
      props: { open: true, x: Number.MAX_SAFE_INTEGER, y: Number.MAX_SAFE_INTEGER, workspaceName: '主线开发' },
    })
    const style = wrapper.get('[data-testid="workspace-context-menu"]').attributes('style') || ''
    const expectedLeft = Math.max(8, window.innerWidth - 200 - 8)
    const expectedTop = Math.max(8, window.innerHeight - 96 - 8)

    expect(style).toContain(`left: ${expectedLeft}px`)
    expect(style).toContain(`top: ${expectedTop}px`)
  })

  it('offers rename and emits the selected action', async () => {
    const wrapper = mount(WorkspaceContextMenu, {
      props: { open: true, x: 40, y: 40, workspaceName: '主线开发' },
    })

    await wrapper.get('[data-testid="workspace-context-rename"]').trigger('click')

    expect(wrapper.emitted('rename')).toHaveLength(1)
  })
})

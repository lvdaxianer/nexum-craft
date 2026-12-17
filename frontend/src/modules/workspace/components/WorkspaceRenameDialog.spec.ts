import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { describe, expect, it } from 'vitest'
import WorkspaceRenameDialog from './WorkspaceRenameDialog.vue'

describe('WorkspaceRenameDialog', () => {
  const global = {
    plugins: [createPinia()],
    stubs: { ElDrawer: { template: '<div><slot name="header" /><slot /><slot name="footer" /></div>' } },
  }

  it('prefills the current workspace name and emits a trimmed name', async () => {
    const wrapper = mount(WorkspaceRenameDialog, {
      props: { open: true, workspaceId: 'workspace-main', submitting: false, error: '' },
      global,
    })

    expect(wrapper.get('input').element.value).toBe('主线开发')
    await wrapper.get('input').setValue('  新名称  ')
    await wrapper.get('[data-testid="rename-confirm"]').trigger('click')

    expect(wrapper.emitted('confirm')).toEqual([['新名称']])
  })

  it('keeps the input visible after an error and disables actions while submitting', async () => {
    const wrapper = mount(WorkspaceRenameDialog, {
      props: { open: true, workspaceId: 'workspace-main', submitting: false, error: '名称已存在' },
      global,
    })

    await wrapper.get('input').setValue('冲突名称')
    expect(wrapper.get('[role="alert"]').text()).toContain('名称已存在')
    expect(wrapper.get('input').element.value).toBe('冲突名称')

    await wrapper.setProps({ submitting: true })
    expect(wrapper.get('[data-testid="rename-confirm"]').attributes('disabled')).toBeDefined()
    expect(wrapper.get('input').attributes('disabled')).toBeDefined()
  })

  it('does not submit a blank name and allows cancelling', async () => {
    const wrapper = mount(WorkspaceRenameDialog, {
      props: { open: true, workspaceId: 'workspace-main', submitting: false, error: '' },
      global,
    })

    await wrapper.get('input').setValue('   ')
    await wrapper.get('[data-testid="rename-confirm"]').trigger('click')
    expect(wrapper.emitted('confirm')).toBeUndefined()

    await wrapper.get('[data-testid="rename-cancel"]').trigger('click')
    expect(wrapper.emitted('close')).toHaveLength(1)
  })

  it('closes with Escape when it is not submitting', async () => {
    const wrapper = mount(WorkspaceRenameDialog, {
      props: { open: true, workspaceId: 'workspace-main', submitting: false, error: '' },
      global,
    })

    await wrapper.get('[data-testid="workspace-rename-dialog"]').trigger('keydown', { key: 'Escape' })

    expect(wrapper.emitted('close')).toHaveLength(1)
  })
})

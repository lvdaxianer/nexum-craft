import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import WorkspaceCloneDialog from './WorkspaceCloneDialog.vue'

describe('WorkspaceCloneDialog', () => {
  it('lets Git Fork choose a branch and emits the selected branch', async () => {
    const wrapper = mount(WorkspaceCloneDialog, {
      props: {
        open: true,
        workspaceName: '主线开发',
        projectType: 'git',
        currentBranch: 'develop',
        branches: ['main', 'develop'],
        branchesLoading: false,
        branchError: '',
        submitting: false,
      },
      global: { stubs: { ElDrawer: { template: '<div><slot name="header" /><slot /><slot name="footer" /></div>' } } },
    })
    expect(wrapper.find('[data-testid="clone-branch-select"]').exists()).toBe(true)
    await wrapper.get('input').setValue('开发副本')
    await wrapper.get('button[data-testid="clone-confirm"]').trigger('click')

    expect(wrapper.emitted('confirm')).toEqual([[{ name: '开发副本', branch: 'develop' }]])
  })

  it('does not render a branch selector for a non-Git Fork', () => {
    const wrapper = mount(WorkspaceCloneDialog, {
      props: {
        open: true,
        workspaceName: '资料副本',
        projectType: 'folder',
        currentBranch: '无 Git 分支',
        branches: [],
        branchesLoading: false,
        branchError: '',
        submitting: false,
      },
      global: { stubs: { ElDrawer: { template: '<div><slot name="header" /><slot /><slot name="footer" /></div>' } } },
    })

    expect(wrapper.find('[data-testid="clone-branch-select"]').exists()).toBe(false)
    expect(wrapper.text()).toContain('不会执行 Git Clone 或切换分支')
  })

  it('allows retrying a failed branch lookup', async () => {
    const wrapper = mount(WorkspaceCloneDialog, {
      props: {
        open: true,
        workspaceName: '主线开发',
        projectType: 'git',
        currentBranch: 'develop',
        branches: ['develop'],
        branchesLoading: false,
        branchError: '分支列表暂不可用',
        submitting: false,
      },
      global: { stubs: { ElDrawer: { template: '<div><slot name="header" /><slot /><slot name="footer" /></div>' } } },
    })

    await wrapper.get('.clone-dialog__retry').trigger('click')

    expect(wrapper.emitted('retryBranches')).toHaveLength(1)
  })
})

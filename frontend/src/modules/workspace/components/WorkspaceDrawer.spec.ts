import { mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import WorkspaceDrawer from './WorkspaceDrawer.vue'

const pushMock = vi.hoisted(() => vi.fn())
vi.mock('vue-router', () => ({
  useRoute: () => ({ params: {}, query: {} }),
  useRouter: () => ({ push: pushMock, replace: vi.fn() }),
}))

describe('WorkspaceDrawer', () => {
  beforeEach(() => {
    window.localStorage.clear()
    pushMock.mockClear()
  })

  function mountDrawer(workspaceId = 'workspace-main') {
    return mount(WorkspaceDrawer, {
      props: { workspaceId },
      global: { plugins: [createPinia()], stubs: { RouterLink: { template: '<a><slot /></a>' } } },
    })
  }

  it('shows the workspace path, branch, and workbench entries', () => {
    const wrapper = mountDrawer()

    expect(wrapper.text()).toContain('/data/nexum/projects/nexum/workspaces/main')
    expect(wrapper.text()).toContain('develop')
    expect(wrapper.text()).toContain('进入会话')
    expect(wrapper.text()).toContain('Coding 工作台')
  })

  it('locks the first uploaded material and keeps the convert action available', async () => {
    const wrapper = mountDrawer()
    const input = wrapper.get('[data-testid="material-upload"]')
    const file = new File(['需求正文'], '原始需求.md', { type: 'text/markdown' })
    Object.defineProperty(input.element, 'files', { value: [file] })

    await input.trigger('change')

    expect(wrapper.text()).toContain('原始需求.md')
    expect(wrapper.text()).toContain('已上传')
    expect(wrapper.find('[data-testid="material-upload"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="convert-requirement"]').attributes('disabled')).toBeUndefined()
  })

  it('requires confirmation before deleting the workspace', async () => {
    const wrapper = mountDrawer()

    await wrapper.get('[data-testid="drawer-delete-workspace"]').trigger('click')

    expect(wrapper.text()).toContain('确认删除工作区？')
  })
})

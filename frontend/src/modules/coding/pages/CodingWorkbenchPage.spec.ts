import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteWorkspaceFile, getCodingWorkspace, runTerminalRequest, saveWorkspaceFile, type CodingFile } from '../api'
import CodingWorkbenchPage from './CodingWorkbenchPage.vue'

vi.mock('../api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../api')>()
  return {
    ...actual,
    getCodingWorkspace: vi.fn(),
    saveWorkspaceFile: vi.fn(),
    deleteWorkspaceFile: vi.fn(),
    runTerminalRequest: vi.fn(),
  }
})

vi.mock('../monaco-adapter', () => ({
  createCodeEditor: vi.fn(async (_container: HTMLElement, options: Record<string, unknown>) => ({
    setValue: vi.fn(),
    getValue: vi.fn(() => String(options.value ?? '')),
    setLanguage: vi.fn(),
    setReadOnly: vi.fn(),
    focus: vi.fn(),
    dispose: vi.fn(),
  })),
}))

const files: CodingFile[] = [
  { id: 'folder-git', name: 'git', path: 'git', kind: 'folder' },
  { id: 'folder-ai-test', name: 'nexum-ai-test', path: 'git/nexum-ai-test', kind: 'folder' },
  { id: 'file-ai-readme', name: 'README.md', path: 'git/nexum-ai-test/README.md', kind: 'file', language: 'markdown', content: '# AI Test\n', saveStatus: 'saved' },
]

async function mountPage() {
  setActivePinia(createPinia())
  vi.mocked(getCodingWorkspace).mockResolvedValue({ files: files.map((file) => ({ ...file })), terminalLines: [], diffLines: [] })
  vi.mocked(runTerminalRequest).mockResolvedValue([])
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/workspaces/:id/coding', component: CodingWorkbenchPage }],
  })
  await router.push('/workspaces/workspace-main/coding')
  await router.isReady()

  const wrapper = mount(CodingWorkbenchPage, {
    global: {
      plugins: [createPinia(), router],
      stubs: { RouterLink: { template: '<a><slot /></a>' } },
    },
  })
  await flushPromises()
  return wrapper
}

describe('CodingWorkbenchPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(saveWorkspaceFile).mockResolvedValue({ ...files[2], saveStatus: 'saved' })
  })

  it('展示工作区编辑器区域，并按嵌套路径渲染文件树，点击文件打开编辑器', async () => {
    const wrapper = await mountPage()

    expect(wrapper.get('h1').text()).toBe('工作区编辑器')
    expect(wrapper.text()).toContain('文件树')
    expect(wrapper.text()).toContain('Agent')
    expect(wrapper.text()).toContain('终端')
    expect(wrapper.text()).toContain('变更预览')

    expect(wrapper.get('[data-dir-path="git"]').text()).toContain('git')
    expect(wrapper.get('[data-dir-path="git/nexum-ai-test"]').text()).toContain('nexum-ai-test')

    await wrapper.get('[data-file-id="file-ai-readme"]').trigger('click')

    expect(wrapper.find('.editor-pane').exists()).toBe(true)
    expect(wrapper.get('#editor-title').text()).toBe('README.md')
  })

  it('Ctrl/Cmd + S 触发保存 API', async () => {
    const wrapper = await mountPage()

    await wrapper.get('[data-file-id="file-ai-readme"]').trigger('click')
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 's', ctrlKey: true, bubbles: true }))
    await flushPromises()

    expect(saveWorkspaceFile).toHaveBeenCalledWith('workspace-main', expect.objectContaining({ id: 'file-ai-readme' }))
  })

  it('使用移动端面板切换器一次只展示一个工作区区域', async () => {
    const wrapper = await mountPage()

    await wrapper.get('[data-panel-tab="agent"]').trigger('click')

    expect(wrapper.get('[data-active-panel]').attributes('data-active-panel')).toBe('agent')
    expect(wrapper.get('[data-panel-tab="agent"]').attributes('aria-selected')).toBe('true')
  })
})

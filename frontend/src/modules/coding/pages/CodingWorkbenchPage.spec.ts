import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteWorkspaceFile, getCodingWorkspace, saveWorkspaceFile, type CodingFile } from '../api'
import CodingWorkbenchPage from './CodingWorkbenchPage.vue'

vi.mock('../api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../api')>()
  return {
    ...actual,
    getCodingWorkspace: vi.fn(),
    saveWorkspaceFile: vi.fn(),
    deleteWorkspaceFile: vi.fn(),
  }
})

vi.mock('../monaco-adapter', () => ({
  createCodeEditor: vi.fn(async (_container: HTMLElement, options: Record<string, unknown>) => ({
    setValue: vi.fn(),
    getValue: vi.fn(() => String(options.value ?? '')),
    setLanguage: vi.fn(),
    setReadOnly: vi.fn(),
    focus: vi.fn(),
    layout: vi.fn(),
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

/**
 * 确保 README 文件行在折叠/合并树中可见（不可见时点击父合并目录展开）。
 *
 * @param wrapper 页面挂载包装器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function ensureReadmeVisible(wrapper: ReturnType<typeof mount>) {
  if (!wrapper.find('[data-file-id="file-ai-readme"]').exists()) {
    await wrapper.get('[data-dir-path="git/nexum-ai-test"]').trigger('click')
  }
}

describe('CodingWorkbenchPage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(saveWorkspaceFile).mockResolvedValue({ ...files[2], saveStatus: 'saved' })
  })

  it('展示工作区编辑器区域，按嵌套路径渲染文件树，且不再渲染 Agent/终端面板', async () => {
    const wrapper = await mountPage()

    expect(wrapper.get('h1').text()).toBe('工作区编辑器')
    expect(wrapper.text()).toContain('文件树')
    expect(wrapper.text()).toContain('变更预览')
    expect(wrapper.findComponent({ name: 'AgentPanel' }).exists()).toBe(false)
    expect(wrapper.findComponent({ name: 'TerminalPanel' }).exists()).toBe(false)
    expect(wrapper.text()).not.toContain('运行检查')

    expect(wrapper.get('[data-dir-path="git/nexum-ai-test"]').text()).toContain('git / nexum-ai-test')
    expect(wrapper.find('[data-dir-path="git"]').exists()).toBe(false)
    await ensureReadmeVisible(wrapper)

    await wrapper.get('[data-file-id="file-ai-readme"]').trigger('click')

    expect(wrapper.find('.editor-pane').exists()).toBe(true)
    expect(wrapper.get('#editor-title').text()).toBe('README.md')
  })

  it('Ctrl/Cmd + S 触发保存 API', async () => {
    const wrapper = await mountPage()

    await ensureReadmeVisible(wrapper)
    await wrapper.get('[data-file-id="file-ai-readme"]').trigger('click')
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 's', ctrlKey: true }))
    await flushPromises()

    expect(saveWorkspaceFile).toHaveBeenCalledWith('workspace-main', expect.objectContaining({ id: 'file-ai-readme' }))
  })
})

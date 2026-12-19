import { flushPromises, mount } from '@vue/test-utils'
import { ElMessageBox, type MessageBoxData } from 'element-plus'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteWorkspaceFile, getCodingWorkspace, saveWorkspaceFile, type CodingFile } from '../api'
import { useCodingStore } from '../stores/coding.store'
import WorkspaceFileTree from './WorkspaceFileTree.vue'

vi.mock('../api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../api')>()
  return {
    ...actual,
    getCodingWorkspace: vi.fn(),
    saveWorkspaceFile: vi.fn(),
    deleteWorkspaceFile: vi.fn(),
  }
})

const files: CodingFile[] = [
  { id: 'folder-git', name: 'git', path: 'git', kind: 'folder' },
  { id: 'folder-ai-test', name: 'nexum-ai-test', path: 'git/nexum-ai-test', kind: 'folder' },
  { id: 'file-ai-readme', name: 'README.md', path: 'git/nexum-ai-test/README.md', kind: 'file', language: 'markdown', content: '# AI Test\n', saveStatus: 'saved' },
  { id: 'file-ai-index', name: 'index.ts', path: 'git/nexum-ai-test/index.ts', kind: 'file', language: 'typescript', content: 'export const answer = 42\n', saveStatus: 'saved' },
  { id: 'file-logo', name: 'logo.png', path: 'git/nexum-ai-test/logo.png', kind: 'file', language: 'plaintext', binary: true, saveStatus: 'saved' },
  { id: 'file-git-config', name: 'config', path: 'git/nexum-ai-test/.git/config', kind: 'file', language: 'plaintext', saveStatus: 'saved' },
  { id: 'folder-nexum', name: '.nexum', path: '.nexum', kind: 'folder' },
  { id: 'file-hidden-skill', name: 'SKILL.md', path: '.nexum/SKILL.md', kind: 'file', language: 'markdown', content: '# hidden\n', saveStatus: 'saved' },
  { id: 'file-dotenv', name: '.env', path: '.env', kind: 'file', language: 'text', content: 'A=1', saveStatus: 'saved' },
]

async function mountTree() {
  setActivePinia(createPinia())
  const store = useCodingStore()
  vi.mocked(getCodingWorkspace).mockResolvedValue({ files: files.map((file) => ({ ...file })), terminalLines: [], diffLines: [] })
  await store.loadWorkspace('ws-1')
  const wrapper = mount(WorkspaceFileTree, { props: { workspaceId: 'ws-1' } })
  return { wrapper, store }
}

describe('WorkspaceFileTree', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(deleteWorkspaceFile).mockResolvedValue(undefined)
  })

  it('按路径嵌套渲染目录与文件，且隐藏 .git 元数据节点', async () => {
    const { wrapper, store } = await mountTree()

    const gitRow = wrapper.get('[data-dir-path="git"]')
    expect(gitRow.text()).toContain('git')

    const aiTestRow = wrapper.get('[data-dir-path="git/nexum-ai-test"]')
    expect(Number(aiTestRow.attributes('data-depth'))).toBeGreaterThan(Number(gitRow.attributes('data-depth')))

    const readmeRow = wrapper.get('[data-file-id="file-ai-readme"]')
    expect(readmeRow.text()).toContain('README.md')
    expect(Number(readmeRow.attributes('data-depth'))).toBeGreaterThan(Number(aiTestRow.attributes('data-depth')))

    expect(wrapper.find('[data-file-id="file-git-config"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('.git')
    expect(wrapper.find('[data-dir-path=".nexum"]').exists()).toBe(false)
    expect(wrapper.find('[data-file-path=".env"]').exists()).toBe(false)
    expect(store.activeFileId).not.toBe('file-hidden-skill')
  })

  it('右击文件夹弹出菜单，点击新建文件时路径前缀定位到该目录', async () => {
    const { wrapper } = await mountTree()
    const promptSpy = vi.spyOn(ElMessageBox, 'prompt').mockResolvedValue({ value: 'git/nexum-ai-test/new-file.md', action: 'confirm' } as MessageBoxData)
    vi.mocked(saveWorkspaceFile).mockImplementation(async (_ws, file) => ({ ...file, saveStatus: 'saved' }))

    await wrapper.get('[data-dir-path="git/nexum-ai-test"]').trigger('contextmenu', { clientX: 80, clientY: 120 })
    expect(document.body.querySelector('[data-testid="folder-context-menu"]')).not.toBeNull()

    document.body.querySelector<HTMLButtonElement>('[data-testid="folder-menu-create"]')!.click()
    await flushPromises()

    expect(promptSpy).toHaveBeenCalledTimes(1)
    expect(promptSpy.mock.calls[0]?.[2]).toMatchObject({ inputValue: 'git/nexum-ai-test/' })
    expect(saveWorkspaceFile).toHaveBeenCalledWith('ws-1', expect.objectContaining({ path: 'git/nexum-ai-test/new-file.md' }))
    wrapper.unmount()
  })

  it('点击文件后 store 记录当前文件、语言、路径并加入打开标签', async () => {
    const { wrapper, store } = await mountTree()

    await wrapper.get('[data-file-id="file-ai-readme"]').trigger('click')

    expect(store.activeFileId).toBe('file-ai-readme')
    expect(store.activeFile?.language).toBe('markdown')
    expect(store.activeFile?.path).toBe('git/nexum-ai-test/README.md')
    expect(store.openTabs).toContain('file-ai-readme')

    await wrapper.get('[data-file-id="file-ai-index"]').trigger('click')
    expect(store.activeFileId).toBe('file-ai-index')
    expect(store.openTabs).toEqual(['file-ai-readme', 'file-ai-index'])
  })

  it('删除文件需确认，确认后调用删除 API 并移除节点', async () => {
    const { wrapper } = await mountTree()
    const confirmSpy = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue({ action: 'confirm' } as MessageBoxData)

    await wrapper.get('[data-delete="file:file-ai-index"]').trigger('click')

    expect(confirmSpy).toHaveBeenCalledTimes(1)
    await flushPromises()

    expect(deleteWorkspaceFile).toHaveBeenCalledWith('ws-1', 'file-ai-index')
    expect(wrapper.find('[data-file-id="file-ai-index"]').exists()).toBe(false)
    expect(wrapper.find('[data-file-id="file-ai-readme"]').exists()).toBe(true)
  })

  it('取消确认则不调用删除 API，文件树保持不变', async () => {
    const { wrapper } = await mountTree()
    vi.spyOn(ElMessageBox, 'confirm').mockRejectedValue(new Error('cancel'))

    await wrapper.get('[data-delete="file:file-ai-index"]').trigger('click')
    await flushPromises()

    expect(deleteWorkspaceFile).not.toHaveBeenCalled()
    expect(wrapper.find('[data-file-id="file-ai-index"]').exists()).toBe(true)
  })

  it('点击新建文件按钮输入路径后调用保存接口并打开新文件', async () => {
    const { wrapper, store } = await mountTree()
    vi.spyOn(ElMessageBox, 'prompt').mockResolvedValue({ value: 'docs/hello.md', action: 'confirm' } as MessageBoxData)
    vi.mocked(saveWorkspaceFile).mockImplementation(async (_ws, file) => ({ ...file, saveStatus: 'saved' }))

    await wrapper.get('[data-testid="create-file"]').trigger('click')
    await flushPromises()

    expect(saveWorkspaceFile).toHaveBeenCalledTimes(1)
    expect(vi.mocked(saveWorkspaceFile).mock.calls[0]?.[1]).toMatchObject({ path: 'docs/hello.md', name: 'hello.md', kind: 'file', content: '' })
    expect(store.activeFile?.path).toBe('docs/hello.md')
    expect(wrapper.text()).toContain('hello.md')
  })

  it('搜索框按文件名或路径过滤文件树', async () => {
    const { wrapper } = await mountTree()

    await wrapper.get('[data-testid="file-search-input"]').setValue('readme.md')

    expect(wrapper.find('[data-file-id="file-ai-readme"]').exists()).toBe(true)
    expect(wrapper.find('[data-file-id="file-ai-index"]').exists()).toBe(false)

    await wrapper.get('[data-testid="file-search-input"]').setValue('not-exist-keyword')
    expect(wrapper.text()).toContain('没有匹配')
  })

  it('删除目录会移除其下所有子孙节点', async () => {
    const { wrapper } = await mountTree()
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue({ action: 'confirm' } as MessageBoxData)

    await wrapper.get('[data-delete="folder:folder-ai-test"]').trigger('click')
    await flushPromises()

    expect(deleteWorkspaceFile).toHaveBeenCalledWith('ws-1', 'folder-ai-test')
    expect(wrapper.find('[data-dir-path="git/nexum-ai-test"]').exists()).toBe(false)
    expect(wrapper.find('[data-file-id="file-ai-readme"]').exists()).toBe(false)
    expect(wrapper.find('[data-dir-path="git"]').exists()).toBe(true)
  })
})

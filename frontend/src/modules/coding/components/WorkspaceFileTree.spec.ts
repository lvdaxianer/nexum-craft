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
  { id: 'file-git-other', name: 'other.md', path: 'git/other.md', kind: 'file', language: 'markdown', content: '# other\n', saveStatus: 'saved' },
  { id: 'file-git-config', name: 'config', path: 'git/nexum-ai-test/.git/config', kind: 'file', language: 'plaintext', saveStatus: 'saved' },
  { id: 'folder-nexum', name: '.nexum', path: '.nexum', kind: 'folder' },
  { id: 'file-hidden-skill', name: 'SKILL.md', path: '.nexum/SKILL.md', kind: 'file', language: 'markdown', content: '# hidden\n', saveStatus: 'saved' },
  { id: 'file-dotenv', name: '.env', path: '.env', kind: 'file', language: 'text', content: 'A=1', saveStatus: 'saved' },
]

interface MountOptions {
  customFiles?: CodingFile[]
  seedExpandedStorage?: boolean
}

async function mountTree(options: MountOptions = {}) {
  window.localStorage.clear()
  if (options.seedExpandedStorage !== false) {
    window.localStorage.setItem('nexum.fileTree.expanded.ws-1', JSON.stringify(['git', 'git/nexum-ai-test']))
  }
  setActivePinia(createPinia())
  const store = useCodingStore()
  const sourceFiles = options.customFiles ?? files
  vi.mocked(getCodingWorkspace).mockResolvedValue({ files: sourceFiles.map((file) => ({ ...file })), terminalLines: [], diffLines: [] })
  await store.loadWorkspace('ws-1')
  if (options.seedExpandedStorage === false) {
    window.localStorage.removeItem('nexum.fileTree.expanded.ws-1')
    store.activeFileId = ''
  }
  const wrapper = mount(WorkspaceFileTree, { props: { workspaceId: 'ws-1' } })
  return { wrapper, store }
}

async function mountChainTree() {
  window.localStorage.clear()
  setActivePinia(createPinia())
  const store = useCodingStore()
  const chainFiles: CodingFile[] = [
    { id: 'folder-git-root', name: 'git', path: 'git', kind: 'folder' },
    { id: 'folder-scene', name: 'scene-editor', path: 'git/scene-editor', kind: 'folder' },
    { id: 'folder-modules', name: 'modules', path: 'git/scene-editor/modules', kind: 'folder' },
    { id: 'folder-app', name: 'app', path: 'git/scene-editor/modules/app', kind: 'folder' },
    { id: 'file-a', name: 'a.ts', path: 'git/scene-editor/modules/app/a.ts', kind: 'file', language: 'typescript', content: 'a', saveStatus: 'saved' },
  ]
  vi.mocked(getCodingWorkspace).mockResolvedValue({ files: chainFiles, terminalLines: [], diffLines: [] })
  await store.loadWorkspace('ws-1')
  const wrapper = mount(WorkspaceFileTree, { props: { workspaceId: 'ws-1' } })
  return { wrapper, store }
}

describe('WorkspaceFileTree', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    window.localStorage.clear()
    vi.mocked(deleteWorkspaceFile).mockResolvedValue(undefined)
  })

  it('按路径嵌套渲染已展开目录与文件，且隐藏 .git 元数据节点', async () => {
    const { wrapper, store } = await mountTree()

    const gitRow = wrapper.get('[data-dir-path="git"]')
    expect(gitRow.attributes('aria-expanded')).toBe('true')
    expect(wrapper.get('[data-dir-path="git/nexum-ai-test"]').text()).toContain('nexum-ai-test')
    expect(wrapper.get('[data-file-id="file-ai-readme"]').text()).toContain('README.md')
    expect(Number(wrapper.get('[data-dir-path="git/nexum-ai-test"]').attributes('data-depth'))).toBeGreaterThan(Number(gitRow.attributes('data-depth')))
    expect(wrapper.find('[data-file-id="file-git-config"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('.git')
    expect(wrapper.find('[data-file-path=".env"]').exists()).toBe(false)
    expect(store.activeFileId).not.toBe('file-hidden-skill')
  })

  it('无本地记忆且清空活动文件时目录初始收起，点击与键盘可切换并写入记忆', async () => {
    const { wrapper } = await mountTree({ seedExpandedStorage: false })
    const gitRow = wrapper.get('[data-dir-path="git"]')

    expect(gitRow.attributes('aria-expanded')).toBe('false')
    expect(wrapper.find('[data-dir-path="git/nexum-ai-test"]').exists()).toBe(false)

    await gitRow.trigger('click')
    expect(wrapper.get('[data-dir-path="git"]').attributes('aria-expanded')).toBe('true')
    expect(wrapper.get('[data-dir-path="git/nexum-ai-test"]').element).toBeTruthy()
    expect(JSON.parse(window.localStorage.getItem('nexum.fileTree.expanded.ws-1') || '[]')).toContain('git')

    await wrapper.get('[data-dir-path="git"]').trigger('keydown', { key: 'Enter' })
    expect(wrapper.get('[data-dir-path="git"]').attributes('aria-expanded')).toBe('false')
  })

  it('全部收起按钮清空展开记忆但保留根级目录行可见', async () => {
    const { wrapper } = await mountTree()
    expect(wrapper.get('[data-dir-path="git/nexum-ai-test"]').element).toBeTruthy()

    await wrapper.get('[data-testid="collapse-all-folders"]').trigger('click')

    expect(wrapper.get('[data-dir-path="git"]').element).toBeTruthy()
    expect(wrapper.find('[data-dir-path="git/nexum-ai-test"]').exists()).toBe(false)
    expect(JSON.parse(window.localStorage.getItem('nexum.fileTree.expanded.ws-1') || 'null')).toEqual([])
  })

  it('合并单链目录显示合并标签，右键新建与删除使用最深真实路径与 ID', async () => {
    const { wrapper } = await mountChainTree()
    const promptSpy = vi.spyOn(ElMessageBox, 'prompt').mockResolvedValue({ value: 'git/scene-editor/modules/app/new.md', action: 'confirm' } as MessageBoxData)
    vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue({ action: 'confirm' } as MessageBoxData)
    vi.mocked(saveWorkspaceFile).mockImplementation(async (_ws, file) => ({ ...file, saveStatus: 'saved' }))

    const mergedPath = 'git/scene-editor/modules/app'
    expect(wrapper.findAll('.tree-row.is-folder')).toHaveLength(1)
    expect(wrapper.get(`[data-dir-path="${mergedPath}"]`).text()).toContain('git / scene-editor / modules / app')
    expect(wrapper.find('[data-dir-path="git"]').exists()).toBe(false)

    await wrapper.get(`[data-dir-path="${mergedPath}"]`).trigger('contextmenu', { clientX: 80, clientY: 120 })
    document.body.querySelector<HTMLButtonElement>('[data-testid="folder-menu-create"]')!.click()
    await flushPromises()
    expect(promptSpy.mock.calls[0]?.[2]).toMatchObject({ inputValue: `${mergedPath}/` })
    expect(saveWorkspaceFile).toHaveBeenCalledWith('ws-1', expect.objectContaining({ path: `${mergedPath}/new.md` }))

    await wrapper.get(`[data-delete="folder:${'folder-app'}"]`).trigger('click')
    await flushPromises()
    expect(deleteWorkspaceFile).toHaveBeenCalledWith('ws-1', 'folder-app')
  })

  it('二进制文件不渲染文字徽标，悬停提示与可访问名称包含完整路径和二进制说明', async () => {
    const { wrapper } = await mountTree()
    const binaryRow = wrapper.get('[data-file-id="file-logo"]')

    expect(binaryRow.find('.tree-row__badge').exists()).toBe(false)
    expect(binaryRow.attributes('title')).toContain('git/nexum-ai-test/logo.png')
    expect(binaryRow.attributes('title')).toContain('二进制')
    expect(binaryRow.attributes('aria-label')).toContain('二进制')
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

  it('删除文件需确认，确认后调用删除 API 并移除当前行', async () => {
    const { wrapper } = await mountTree()
    const confirmSpy = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue({ action: 'confirm' } as MessageBoxData)

    await wrapper.get('[data-delete="file:file-ai-index"]').trigger('click')
    await flushPromises()

    expect(confirmSpy).toHaveBeenCalledTimes(1)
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

  it('搜索框按文件名或路径过滤并临时展开匹配分支，清空后恢复原记忆', async () => {
    const { wrapper } = await mountTree({ seedExpandedStorage: false })

    await wrapper.get('[data-testid="file-search-input"]').setValue('readme.md')
    expect(wrapper.find('[data-file-id="file-ai-readme"]').exists()).toBe(true)
    expect(wrapper.find('[data-file-id="file-ai-index"]').exists()).toBe(false)

    await wrapper.get('[data-testid="file-search-input"]').setValue('not-exist-keyword')
    expect(wrapper.text()).toContain('没有匹配')

    await wrapper.get('[data-testid="file-search-input"]').setValue('')
    expect(wrapper.find('[data-file-id="file-ai-readme"]').exists()).toBe(false)
    expect(window.localStorage.getItem('nexum.fileTree.expanded.ws-1')).toBeNull()
  })

  it('删除目录会移除其下所有子孙节点并保留同级根目录', async () => {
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

import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteWorkspaceFile, getCodingWorkspace, runTerminalRequest, saveWorkspaceFile, type CodingFile } from '../api'
import { useCodingStore } from '../stores/coding.store'
import { languageForPath } from '../editor-languages'
import CodeEditorPane from './CodeEditorPane.vue'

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

const editorHandle = {
  setValue: vi.fn(),
  getValue: vi.fn(() => ''),
  setLanguage: vi.fn(),
  setReadOnly: vi.fn(),
  focus: vi.fn(),
  dispose: vi.fn(),
}

let capturedOptions: Record<string, unknown> = {}

vi.mock('../monaco-adapter', () => ({
  createCodeEditor: vi.fn(async (_container: HTMLElement, options: Record<string, unknown>) => {
    capturedOptions = options
    return editorHandle
  }),
}))

const files: CodingFile[] = [
  { id: 'file-ai-index', name: 'index.ts', path: 'git/nexum-ai-test/index.ts', kind: 'file', language: 'typescript', content: 'export const answer = 42\n', saveStatus: 'saved' },
  { id: 'file-app', name: 'App.vue', path: 'git/nexum-ai-test/App.vue', kind: 'file', language: 'vue', content: '<template><main /></template>\n', saveStatus: 'saved' },
  { id: 'file-logo', name: 'logo.png', path: 'git/nexum-ai-test/logo.png', kind: 'file', language: 'plaintext', binary: true, saveStatus: 'saved' },
]

async function mountPane(activeFileId = 'file-ai-index') {
  setActivePinia(createPinia())
  const store = useCodingStore()
  vi.mocked(getCodingWorkspace).mockResolvedValue({ files: files.map((file) => ({ ...file })), terminalLines: [], diffLines: [] })
  await store.loadWorkspace('ws-1')
  store.selectFile(activeFileId)
  const wrapper = mount(CodeEditorPane, { props: { workspaceId: 'ws-1' } })
  mountedWrappers.push(wrapper)
  await flushPromises()
  return { wrapper, store }
}

const mountedWrappers: VueWrapper[] = []

describe('languageForPath', () => {
  it('按扩展名映射语言 id', () => {
    expect(languageForPath('src/index.ts')).toBe('typescript')
    expect(languageForPath('src/app.js')).toBe('javascript')
    expect(languageForPath('src/App.vue')).toBe('html')
    expect(languageForPath('backend/Main.java')).toBe('java')
    expect(languageForPath('package.json')).toBe('javascript')
    expect(languageForPath('README.md')).toBe('markdown')
    expect(languageForPath('deploy.yaml')).toBe('yaml')
    expect(languageForPath('scripts/build.sh')).toBe('shell')
    expect(languageForPath('assets/logo.png')).toBe('plaintext')
  })
})

describe('CodeEditorPane', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  afterEach(() => {
    while (mountedWrappers.length) mountedWrappers.pop()!.unmount()
  })

  it('通过编辑器适配层打开当前文件，编辑后记录草稿与未保存状态', async () => {
    const { wrapper, store } = await mountPane()

    expect(wrapper.get('#editor-title').text()).toBe('index.ts')
    expect(wrapper.text()).toContain('git/nexum-ai-test/index.ts')
    expect(capturedOptions.value).toBe('export const answer = 42\n')
    expect(capturedOptions.language).toBe('typescript')
    expect(capturedOptions.readOnly).toBe(false)

    const onChange = capturedOptions.onChange as (value: string) => void
    onChange('export const answer = 43\n')
    await flushPromises()

    expect(store.activeFile?.content).toBe('export const answer = 43\n')
    expect(store.activeFile?.saveStatus).toBe('unsaved')
    expect(wrapper.get('.editor-status').text()).toBe('未保存')
  })

  it('Vue 文件以 html 语法交给适配层', async () => {
    await mountPane('file-app')
    expect(capturedOptions.language).toBe('html')
  })

  it('Ctrl/Cmd + S 调用保存 API 并回到已保存状态', async () => {
    const { store } = await mountPane()
    vi.mocked(saveWorkspaceFile).mockResolvedValue({ ...files[0], content: 'export const answer = 43\n', saveStatus: 'saved' })

    const onChange = capturedOptions.onChange as (value: string) => void
    onChange('export const answer = 43\n')
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 's', ctrlKey: true, bubbles: true }))
    await flushPromises()

    expect(saveWorkspaceFile).toHaveBeenCalledWith('ws-1', expect.objectContaining({ id: 'file-ai-index', content: 'export const answer = 43\n' }))
    expect(store.activeFile?.saveStatus).toBe('saved')
  })

  it('保存失败时保留草稿、显示失败状态，重试再次调用保存 API', async () => {
    const { wrapper, store } = await mountPane()
    vi.mocked(saveWorkspaceFile).mockRejectedValue(new Error('网络异常'))

    const onChange = capturedOptions.onChange as (value: string) => void
    onChange('export const answer = 43\n')
    window.dispatchEvent(new KeyboardEvent('keydown', { key: 's', metaKey: true, bubbles: true }))
    await flushPromises()

    expect(store.activeFile?.saveStatus).toBe('failed')
    expect(store.activeFile?.content).toBe('export const answer = 43\n')
    expect(wrapper.get('.editor-status').text()).toBe('保存失败')
    expect(wrapper.find('[data-retry-save]').exists()).toBe(true)
    vi.mocked(saveWorkspaceFile).mockResolvedValue({ ...files[0], saveStatus: 'saved' })
    await wrapper.get('[data-retry-save]').trigger('click')
    await flushPromises()

    expect(saveWorkspaceFile).toHaveBeenCalledTimes(2)
    expect(store.activeFile?.saveStatus).toBe('saved')
  })

  it('焦点位于普通输入框时 Ctrl/Cmd + S 不触发保存', async () => {
    await mountPane()
    const input = document.createElement('input')
    document.body.appendChild(input)

    input.dispatchEvent(new KeyboardEvent('keydown', { key: 's', ctrlKey: true, bubbles: true }))
    await flushPromises()

    expect(saveWorkspaceFile).not.toHaveBeenCalled()
    input.remove()
  })

  it('焦点位于编辑器外非输入区域时 Ctrl/Cmd + S 正常保存', async () => {
    await mountPane()
    vi.mocked(saveWorkspaceFile).mockResolvedValue({ ...files[0], saveStatus: 'saved' })

    document.body.dispatchEvent(new KeyboardEvent('keydown', { key: 's', metaKey: true, bubbles: true }))
    await flushPromises()

    expect(saveWorkspaceFile).toHaveBeenCalledTimes(1)
  })

  it('二进制文件展示不可编辑状态并锁定适配层', async () => {
    const { wrapper } = await mountPane('file-logo')

    expect(wrapper.text()).toContain('二进制文件不可编辑')
    expect(capturedOptions.readOnly).toBe(true)
  })
})

import { flushPromises, mount } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteWorkspaceFile, getCodingWorkspace, saveWorkspaceFile, type CodingFile } from '../api'
import { useCodingStore } from '../stores/coding.store'
import WorkspaceEditorBody from './WorkspaceEditorBody.vue'

vi.mock('../api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../api')>()
  return {
    ...actual,
    getCodingWorkspace: vi.fn(),
    saveWorkspaceFile: vi.fn(),
    deleteWorkspaceFile: vi.fn(),
  }
})

const bodyEditorHandles: Array<{ layout: ReturnType<typeof vi.fn> }> = []

vi.mock('../monaco-adapter', () => ({
  createCodeEditor: vi.fn(async (_container: HTMLElement, _options: Record<string, unknown>) => {
    const handle = { layout: vi.fn(), setValue: vi.fn(), getValue: vi.fn(() => ''), setLanguage: vi.fn(), setReadOnly: vi.fn(), focus: vi.fn(), dispose: vi.fn() }
    bodyEditorHandles.push(handle)
    return handle
  }),
}))

class MockTerminal {
  static last: MockTerminal | null = null
  written = ''
  constructor() { MockTerminal.last = this }
  loadAddon() {}
  open() {}
  write(text: string) { this.written += text }
  onData() {}
  clear() {}
  reset() {}
  dispose() {}
}

vi.mock('@xterm/xterm', () => ({ Terminal: MockTerminal }))
vi.mock('@xterm/addon-fit', () => ({ FitAddon: class { fit() {} } }))

const files: CodingFile[] = [
  { id: 'folder-git', name: 'git', path: 'git', kind: 'folder' },
  { id: 'file-ai-index', name: 'index.ts', path: 'git/index.ts', kind: 'file', language: 'typescript', content: 'export const answer = 42\n', saveStatus: 'saved' },
]

async function mountBody() {
  setActivePinia(createPinia())
  const store = useCodingStore()
  vi.mocked(getCodingWorkspace).mockResolvedValue({ files: files.map((file) => ({ ...file })), terminalLines: [], diffLines: [] })
  const wrapper = mount(WorkspaceEditorBody, { props: { workspaceId: 'ws-1' } })
  await flushPromises()
  return { wrapper, store }
}

describe('WorkspaceEditorBody 终端面板', () => {
  beforeAll(() => {
    vi.stubGlobal('ResizeObserver', class { observe() {} unobserve() {} disconnect() {} })
  })

  beforeEach(() => {
    MockTerminal.last = null
    bodyEditorHandles.length = 0
  })

  it('终端面板默认收起，仅渲染切换按钮', async () => {
    const { wrapper } = await mountBody()

    expect(wrapper.find('[data-testid="editor-terminal-panel"]').exists()).toBe(false)
    const toggle = wrapper.get('[data-testid="terminal-toggle"]')
    expect(toggle.attributes('aria-pressed')).toBe('false')
    expect(MockTerminal.last).toBeNull()
  })

  it('展开后面板渲染终端组件，折叠后面板消失', async () => {
    const { wrapper } = await mountBody()

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="editor-terminal-panel"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="editor-terminal-panel"]').find('[data-testid="workspace-terminal"]').exists()).toBe(true)
    expect(MockTerminal.last).toBeTruthy()
    expect(wrapper.get('[data-testid="terminal-toggle"]').attributes('aria-pressed')).toBe('true')

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()

    expect(wrapper.find('[data-testid="editor-terminal-panel"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="terminal-toggle"]').attributes('aria-pressed')).toBe('false')
  })

  it('终端面板展开与折叠后都触发 Monaco relayout', async () => {
    const { wrapper, store } = await mountBody()
    store.selectFile('file-ai-index')
    await flushPromises()
    const handle = bodyEditorHandles[0]
    expect(handle).toBeTruthy()

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()
    const callsAfterOpen = handle.layout.mock.calls.length
    expect(callsAfterOpen).toBeGreaterThan(0)

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()
    expect(handle.layout.mock.calls.length).toBeGreaterThan(callsAfterOpen)
  })

  it('右侧抽屉的关闭按钮可直接收起终端面板', async () => {
    const { wrapper } = await mountBody()

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.get('[data-testid="editor-dock-close"]').attributes('aria-label')).toBe('关闭工作区终端面板')

    await wrapper.get('[data-testid="editor-dock-close"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="editor-terminal-panel"]').exists()).toBe(false)
    expect(wrapper.get('[data-testid="terminal-toggle"]').attributes('aria-pressed')).toBe('false')
  })

  it('终端与变更预览切换时保留终端实例，文件树可折叠展开', async () => {
    const { wrapper } = await mountBody()

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()
    const terminalInstance = MockTerminal.last
    expect(terminalInstance).toBeTruthy()

    await wrapper.get('[data-testid="diff-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('.diff-panel').exists()).toBe(true)
    expect(wrapper.get('[data-testid="editor-terminal-panel"]').attributes('style')).toContain('display: none')

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()
    expect(MockTerminal.last).toBe(terminalInstance)
    expect(wrapper.get('[data-testid="editor-terminal-panel"]').attributes('style') || '').not.toContain('display: none')

    expect(wrapper.find('.file-tree').exists()).toBe(true)
    await wrapper.get('[data-testid="file-tree-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('.file-tree').exists()).toBe(false)
    expect(wrapper.get('[data-testid="file-tree-toggle"]').attributes('aria-pressed')).toBe('false')
  })

  it('统一提供上传资料、自动同步、版本管理和工作区详情入口（含终端内上传入口）', async () => {
    const { wrapper } = await mountBody()

    await wrapper.get('[data-testid="upload-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="material-upload"]').exists()).toBe(true)

    await wrapper.get('[data-testid="terminal-toggle"]').trigger('click')
    await flushPromises()
    await wrapper.get('[data-testid="terminal-upload-entry"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="material-upload"]').exists()).toBe(true)

    await wrapper.get('[data-testid="sync-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('.sync-status-panel').exists()).toBe(true)

    await wrapper.get('[data-testid="editor-versions-entry"]').trigger('click')
    await wrapper.get('[data-testid="editor-detail-entry"]').trigger('click')
    expect(wrapper.emitted('openVersions')).toBeTruthy()
    expect(wrapper.emitted('openDetail')).toBeTruthy()
  })
})

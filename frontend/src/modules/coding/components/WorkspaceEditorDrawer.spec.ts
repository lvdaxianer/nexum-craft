import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { deleteWorkspaceFile, getCodingWorkspace, saveWorkspaceFile, type CodingFile } from '../api'
import { useCodingStore } from '../stores/coding.store'
import WorkspaceEditorDrawer from './WorkspaceEditorDrawer.vue'

vi.mock('../api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../api')>()
  return {
    ...actual,
    getCodingWorkspace: vi.fn(),
    saveWorkspaceFile: vi.fn(),
    deleteWorkspaceFile: vi.fn(),
  }
})

export const editorHandles: Array<{ layout: ReturnType<typeof vi.fn> }> = []

vi.mock('../monaco-adapter', () => ({
  createCodeEditor: vi.fn(async (_container: HTMLElement, _options: Record<string, unknown>) => {
    const handle = { layout: vi.fn(), setValue: vi.fn(), getValue: vi.fn(() => ''), setLanguage: vi.fn(), setReadOnly: vi.fn(), focus: vi.fn(), dispose: vi.fn() }
    editorHandles.push(handle)
    return handle
  }),
}))

const files: CodingFile[] = [
  { id: 'folder-git', name: 'git', path: 'git', kind: 'folder' },
  { id: 'file-ai-index', name: 'index.ts', path: 'git/index.ts', kind: 'file', language: 'typescript', content: 'export const answer = 42\n', saveStatus: 'saved' },
]

async function mountDrawer() {
  setActivePinia(createPinia())
  const store = useCodingStore()
  vi.mocked(getCodingWorkspace).mockResolvedValue({ files: files.map((file) => ({ ...file })), terminalLines: [], diffLines: [] })
  const wrapper = mount(WorkspaceEditorDrawer, { props: { workspaceId: 'ws-1', modelValue: true } })
  await flushPromises()
  return { wrapper, store }
}

describe('WorkspaceEditorDrawer', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    editorHandles.length = 0
  })

  afterEach(() => {
    vi.useRealTimers()
    while (mountedWrappers.length) mountedWrappers.pop()!.unmount()
  })

  it('抽屉默认铺满主工作区打开，变更预览与终端收纳进可关闭的右侧抽屉', async () => {
    const { wrapper } = await mountDrawer()
    mountedWrappers.push(wrapper)
    await vi.advanceTimersByTimeAsync(400)

    expect(wrapper.find('[data-testid="workspace-editor-drawer"]').exists()).toBe(true)
    expect(wrapper.get('[data-testid="workspace-editor-drawer"]').classes()).not.toContain('workspace-editor-drawer--fullscreen')
    expect(wrapper.get('[data-testid="workspace-editor-drawer"]').attributes('style')).toContain('width: 100%')
    expect(wrapper.find('[data-file-id="file-ai-index"]').exists()).toBe(true)
    expect(wrapper.find('.editor-pane').exists()).toBe(true)
    expect(wrapper.find('.diff-panel').exists()).toBe(false)
    expect(wrapper.find('[data-testid="editor-terminal-panel"]').exists()).toBe(false)

    await wrapper.get('[data-testid="diff-toggle"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="editor-dock"] .diff-panel').exists()).toBe(true)
    expect(wrapper.get('[data-testid="editor-dock-close"]').text()).toContain('关闭')

    await wrapper.get('[data-testid="editor-dock-close"]').trigger('click')
    await flushPromises()
    expect(wrapper.find('[data-testid="editor-dock"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="terminal-toggle"]').exists()).toBe(true)
  })

  it('抽屉打开完成后与全屏切换后都触发 Monaco layout', async () => {
    const { wrapper } = await mountDrawer()
    mountedWrappers.push(wrapper)
    await vi.advanceTimersByTimeAsync(400)
    const handle = editorHandles[0]
    expect(handle).toBeTruthy()
    expect(handle.layout).toHaveBeenCalled()

    await wrapper.get('[data-testid="editor-fullscreen-toggle"]').trigger('click')
    await vi.advanceTimersByTimeAsync(400)

    expect(wrapper.get('[data-testid="workspace-editor-drawer"]').attributes('data-fullscreen')).toBe('true')
    expect(handle.layout.mock.calls.length).toBeGreaterThanOrEqual(2)

    await wrapper.get('[data-testid="editor-fullscreen-toggle"]').trigger('click')
    await vi.advanceTimersByTimeAsync(400)
    expect(wrapper.get('[data-testid="workspace-editor-drawer"]').attributes('data-fullscreen')).toBe('false')
    expect(handle.layout.mock.calls.length).toBeGreaterThanOrEqual(3)
  })

  it('抽屉面板宽度过渡结束时立即触发 layout（不等兜底定时器）', async () => {
    const { wrapper } = await mountDrawer()
    mountedWrappers.push(wrapper)
    await vi.advanceTimersByTimeAsync(400)
    const handle = editorHandles[0]

    // 先做一次全屏切换：scheduleRelayout 在面板已渲染时惰性绑定 transitionend 监听
    await wrapper.get('[data-testid="editor-fullscreen-toggle"]').trigger('click')
    await vi.advanceTimersByTimeAsync(400)
    const callsBefore = handle.layout.mock.calls.length

    const panel = wrapper.get('[data-testid="workspace-editor-drawer"]').element as HTMLElement
    const event = new Event('transitionend', { bubbles: true })
    Object.defineProperty(event, 'propertyName', { value: 'width' })
    panel.dispatchEvent(event)
    await flushPromises()

    expect(handle.layout.mock.calls.length).toBe(callsBefore + 1)
  })

  it('关闭再打开后未保存草稿与状态保留', async () => {
    const { wrapper, store } = await mountDrawer()
    mountedWrappers.push(wrapper)
    await vi.advanceTimersByTimeAsync(400)

    store.selectFile('file-ai-index')
    store.updateFileContent('file-ai-index', 'export const answer = 43\n')
    await flushPromises()
    expect(wrapper.find('[data-tab-id="file-ai-index"] .editor-tab__dirty').exists()).toBe(true)

    await wrapper.setProps({ modelValue: false })
    await flushPromises()
    expect(store.activeFile?.saveStatus).toBe('unsaved')

    await wrapper.setProps({ modelValue: true })
    await vi.advanceTimersByTimeAsync(400)
    expect(store.activeFile?.content).toBe('export const answer = 43\n')
    expect(wrapper.find('[data-tab-id="file-ai-index"] .editor-tab__dirty').exists()).toBe(true)
  })
})

const mountedWrappers: VueWrapper[] = []

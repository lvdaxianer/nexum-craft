import { flushPromises, mount } from '@vue/test-utils'
import { beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'
import * as sessionApi from '../api'
import WorkspaceTerminal from './WorkspaceTerminal.vue'

class MockTerminal {
  static last: MockTerminal | null = null
  written = ''
  dataCallback: ((data: string) => void) | null = null
  constructor() { MockTerminal.last = this }
  loadAddon() {}
  open() {}
  write(text: string) { this.written += text }
  onData(callback: (data: string) => void) { this.dataCallback = callback }
  clear() {}
  reset() {}
  dispose() {}
}

vi.mock('@xterm/xterm', () => ({ Terminal: MockTerminal }))
vi.mock('@xterm/addon-fit', () => ({ FitAddon: class { fit() {} } }))

describe('WorkspaceTerminal', () => {
  beforeAll(() => {
    vi.stubGlobal('ResizeObserver', class { observe() {} unobserve() {} disconnect() {} })
  })

  beforeEach(() => {
    MockTerminal.last = null
    vi.restoreAllMocks()
  })

  function mountTerminal() {
    return mount(WorkspaceTerminal, { props: { workspaceId: 'workspace-main' } })
  }

  async function type(command: string) {
    const terminal = MockTerminal.last
    expect(terminal).toBeTruthy()
    for (const char of command) terminal!.dataCallback?.(char)
    terminal!.dataCallback?.('\r')
    await flushPromises()
    return terminal!
  }

  it('prints a welcome line and prompt on startup', async () => {
    mountTerminal()
    await flushPromises()

    expect(MockTerminal.last!.written).toContain('命令仅在工作区内执行')
    expect(MockTerminal.last!.written).toContain('id:workspace-main:~$')
  })

  it('sends typed commands to the sandbox API and updates cwd', async () => {
    const exec = vi.spyOn(sessionApi, 'execWorkspaceTerminalRequest')
      .mockResolvedValue({ output: 'references/  git/\n', cwd: '/references', exitCode: 0, truncated: false })
    mountTerminal()
    await flushPromises()

    const terminal = await type('ls')

    expect(exec).toHaveBeenCalledWith('workspace-main', 'ls', '/')
    expect(terminal.written).toContain('references/  git/')
    expect(terminal.written).toContain('id:workspace-main:/references$')
  })

  it('clears the screen locally without calling the API', async () => {
    const exec = vi.spyOn(sessionApi, 'execWorkspaceTerminalRequest')
    const clearSpy = vi.spyOn(MockTerminal.prototype, 'clear')
    mountTerminal()
    await flushPromises()

    await type('clear')

    expect(exec).not.toHaveBeenCalled()
    expect(clearSpy).toHaveBeenCalled()
  })

  it('walks command history with arrow keys', async () => {
    vi.spyOn(sessionApi, 'execWorkspaceTerminalRequest')
      .mockResolvedValue({ output: '', cwd: '/', exitCode: 0, truncated: false })
    mountTerminal()
    await flushPromises()
    await type('pwd')

    const terminal = MockTerminal.last!
    terminal.written = ''
    terminal.dataCallback?.('[A')

    expect(terminal.written).toContain('pwd')
  })

  it('does not expose terminal upload controls or drag-and-drop upload behavior', async () => {
    const wrapper = mountTerminal()
    await flushPromises()

    expect(wrapper.find('[data-testid="workspace-terminal"] [data-testid="terminal-upload-button"]').exists()).toBe(false)
    expect(wrapper.find('[data-testid="workspace-terminal"] [data-testid="terminal-upload-input"]').exists()).toBe(false)

    const file = new File(['demo'], '竞品分析.pdf', { type: 'application/pdf' })
    await wrapper.trigger('drop', { dataTransfer: { files: [file] } })
    await flushPromises()

    expect(MockTerminal.last!.written).not.toContain('上传')
  })

  it('shows API errors inside the terminal instead of crashing', async () => {
    vi.spyOn(sessionApi, 'execWorkspaceTerminalRequest').mockRejectedValue(new Error('命令不在白名单内'))
    mountTerminal()
    await flushPromises()

    const terminal = await type('rm -rf /')

    expect(terminal.written).toContain('✗ 命令不在白名单内')
    expect(terminal.written).toContain('id:workspace-main:~$')
  })
})

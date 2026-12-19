<script setup lang="ts">
import { onBeforeUnmount, onMounted, shallowRef, useTemplateRef, watch } from 'vue'
import { execWorkspaceTerminalRequest } from '../api'

interface Props {
  workspaceId: string
}

const props = defineProps<Props>()

const containerRef = useTemplateRef<HTMLElement>('containerRef')
const isReady = shallowRef(false)
const isBusy = shallowRef(false)
const loadError = shallowRef('')

let terminal: import('@xterm/xterm').Terminal | null = null
let fitAddon: import('@xterm/addon-fit').FitAddon | null = null
let resizeObserver: ResizeObserver | null = null

const PROMPT_COLOR = '\u001B[32m'
const DIM = '\u001B[2m'
const RESET = '\u001B[0m'

const state = {
  cwd: '/',
  buffer: '',
  history: [] as string[],
  historyIndex: -1,
  draft: '',
}

function promptText(): string {
  const location = state.cwd === '/' ? '~' : state.cwd
  return `${PROMPT_COLOR}id:${props.workspaceId}:${location}$${RESET} `
}

function writeLine(text: string): void {
  terminal?.write(text.replace(/\n/g, '\r\n'))
}

function writePrompt(): void {
  terminal?.write(promptText())
}

function rewriteInput(next: string): void {
  state.buffer = next
  terminal?.write(`\r\u001B[K${promptText()}${next}`)
}

async function runCommand(command: string): Promise<void> {
  if (!terminal) return
  if (command.trim() === 'clear') {
    terminal.clear()
    return
  }
  isBusy.value = true
  try {
    const result = await execWorkspaceTerminalRequest(props.workspaceId, command, state.cwd)
    if (result.output) writeLine(result.output)
    if (result.truncated) writeLine(`${DIM}… 输出已截断${RESET}\n`)
    state.cwd = result.cwd || state.cwd
  } catch (error) {
    writeLine(`✗ ${error instanceof Error ? error.message : '命令执行失败，请重试。'}\n`)
  } finally {
    isBusy.value = false
  }
}

function handleData(data: string): void {
  if (!terminal || isBusy.value) return
  for (const char of data) {
    if (char === '\r') {
      const command = state.buffer
      state.buffer = ''
      state.historyIndex = -1
      state.draft = ''
      terminal.write('\r\n')
      if (command.trim()) {
        state.history.push(command)
        if (state.history.length > 100) state.history.shift()
        void runCommand(command).then(writePrompt)
      } else {
        writePrompt()
      }
    } else if (char === '\u007F') {
      if (state.buffer.length) {
        state.buffer = Array.from(state.buffer).slice(0, -1).join('')
        terminal.write('\b \b')
      }
    } else if (char === '\u0003') {
      state.buffer = ''
      terminal.write('^C\r\n')
      writePrompt()
    } else if (char === '\u000C') {
      terminal.clear()
      terminal.write(promptText() + state.buffer)
    } else if (char === '\u001B') {
      // 转义序列在 onData 中以整段形式到达，这里不逐字符处理
    } else if (char >= ' ') {
      state.buffer += char
      terminal.write(char)
    }
  }
  if (data === '\u001B[A' || data === '\u001B[B') {
    if (!state.history.length) return
    if (state.historyIndex === -1) {
      state.draft = state.buffer
      state.historyIndex = state.history.length
    }
    state.historyIndex += data === '\u001B[A' ? -1 : 1
    if (state.historyIndex < 0) state.historyIndex = 0
    if (state.historyIndex >= state.history.length) {
      state.historyIndex = -1
      rewriteInput(state.draft)
    } else {
      rewriteInput(state.history[state.historyIndex])
    }
  }
}

function safeFit(): void {
  const element = containerRef.value
  if (!element || element.clientWidth === 0 || element.clientHeight === 0) return
  try { fitAddon?.fit() } catch { /* 容器尺寸未就绪时忽略 */ }
}

async function initialize(): Promise<void> {
  if (!containerRef.value) return
  try {
    const [{ Terminal }, { FitAddon }] = await Promise.all([import('@xterm/xterm'), import('@xterm/addon-fit')])
    terminal = new Terminal({
      convertEol: false,
      cursorBlink: true,
      fontSize: 12,
      fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace',
      scrollback: 500,
      theme: {
        background: '#1d2420',
        foreground: '#c8d2c9',
        cursor: '#7ee2a8',
        selectionBackground: '#2f4a3a',
      },
    })
    fitAddon = new FitAddon()
    terminal.loadAddon(fitAddon)
    terminal.open(containerRef.value)
    safeFit()
    terminal.onData(handleData)
    writeLine(`${DIM}工作区终端 · 命令仅在工作区内执行，输入 help 查看可用命令${RESET}\n`)
    writePrompt()
    resizeObserver = new ResizeObserver(() => safeFit())
    resizeObserver.observe(containerRef.value)
    isReady.value = true
  } catch {
    loadError.value = '终端初始化失败，请重试。'
  }
}

watch(() => props.workspaceId, () => {
  state.cwd = '/'
  state.buffer = ''
  state.history = []
  state.historyIndex = -1
  terminal?.reset()
  writeLine(`${DIM}已切换到工作区 ${props.workspaceId}${RESET}\n`)
  writePrompt()
})

onMounted(() => { void initialize() })

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
  terminal?.dispose()
  terminal = null
})
</script>

<template>
  <div
    class="workspace-terminal"
    data-testid="workspace-terminal"
  >
    <div class="workspace-terminal__header">
      <span class="workspace-terminal__title">工作区终端</span>
    </div>
    <p v-if="loadError" class="workspace-terminal__error" role="alert">{{ loadError }}</p>
    <div v-show="!loadError" ref="containerRef" class="workspace-terminal__screen" aria-label="工作区终端" />
    <p class="workspace-terminal__hint">命令仅在工作区内执行；可点上方「上传资料」或文件树「上传资料」传文件到 references/raw</p>
  </div>
</template>

<style lang="scss" scoped>
.workspace-terminal {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  gap: 0.5rem;
  padding: 0.7rem;
  border-radius: var(--radius-md);
}

.workspace-terminal__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.workspace-terminal__title {
  color: var(--color-text-muted);
  font-size: 0.62rem;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.workspace-terminal__screen {
  min-height: 0;
  flex: 1;
  overflow: hidden;
  padding: 0.5rem;
  border-radius: var(--radius-md);
  background: #1d2420;
}

.workspace-terminal__screen :deep(.xterm) {
  height: 100%;
}

.workspace-terminal__hint {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 0.62rem;
  text-align: center;
}

.workspace-terminal__error {
  margin: 0;
  padding: 0.6rem 0.7rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.72rem;
}
</style>

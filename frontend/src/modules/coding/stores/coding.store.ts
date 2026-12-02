import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { getMockDiffLines, getMockFiles, getMockTerminalLines, saveWorkspaceFile, type CodingFile, type DiffLine, type FileSaveStatus, type TerminalLine } from '../api'

const TERMINAL_DELAY_MS = 300

export const useCodingStore = defineStore('coding', () => {
  const workspaceId = shallowRef('workspace-main')
  const fileState = shallowRef<CodingFile[]>(getMockFiles(workspaceId.value))
  const activeFileId = shallowRef('file-app')
  const terminalState = shallowRef<TerminalLine[]>(getMockTerminalLines())
  const diffState = shallowRef<DiffLine[]>(getMockDiffLines())
  const terminalStatus = shallowRef<'idle' | 'running' | 'success' | 'failed'>('success')

  const fileStateById = computed(() => new Map(fileState.value.map((file) => [file.id, file])))
  const activeFile = computed(() => fileStateById.value.get(activeFileId.value))

  /**
   * 加载工作区文件、终端和 Diff Mock 数据。
   * @param id 工作区标识
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function loadWorkspace(id: string) {
    if (workspaceId.value === id && fileState.value.length) return
    workspaceId.value = id
    fileState.value = getMockFiles(id)
    activeFileId.value = fileState.value.find((file) => file.kind === 'file')?.id || ''
    terminalState.value = getMockTerminalLines()
    diffState.value = getMockDiffLines()
  }

  /**
   * 选择一个可编辑文件。
   * @param id 文件标识
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function selectFile(id: string) {
    const file = fileStateById.value.get(id)
    if (file?.kind === 'file') activeFileId.value = id
  }

  /**
   * 更新文件草稿并标记为未保存。
   * @param id 文件标识
   * @param content 文件内容
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function updateFileContent(id: string, content: string) {
    fileState.value = fileState.value.map((file) => file.id === id ? { ...file, content, saveStatus: 'unsaved' as const } : file)
  }

  /**
   * 保存当前文件并保留失败后的重试状态。
   * @param id 文件标识
   * @return 是否保存成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function saveFile(id = activeFileId.value) {
    const file = fileStateById.value.get(id)
    if (!file?.content || file.saveStatus === 'saving') return false

    updateSaveStatus(id, 'saving')
    try {
      const savedFile = await saveWorkspaceFile(workspaceId.value, { ...file, saveStatus: 'saving' })
      fileState.value = fileState.value.map((item) => item.id === id ? savedFile : item)
      return true
    } catch {
      updateSaveStatus(id, 'failed')
      return false
    }
  }

  /**
   * 更新文件保存状态。
   * @param id 文件标识
   * @param saveStatus 目标保存状态
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function updateSaveStatus(id: string, saveStatus: FileSaveStatus) {
    fileState.value = fileState.value.map((file) => file.id === id ? { ...file, saveStatus } : file)
  }

  /**
   * 运行一条终端命令并追加结果输出。
   * @param command 待运行命令
   * @return 命令执行 Promise
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function runTerminal(command = 'pnpm test') {
    if (terminalStatus.value === 'running') return
    terminalStatus.value = 'running'
    terminalState.value = [...terminalState.value, { id: `terminal-${Date.now()}`, type: 'command', content: `$ ${command}` }]
    await new Promise((resolve) => window.setTimeout(resolve, TERMINAL_DELAY_MS))
    terminalState.value = [...terminalState.value, { id: `terminal-${Date.now()}-result`, type: 'success', content: '✓ 命令执行完成，所有检查通过' }]
    terminalStatus.value = 'success'
  }

  /**
   * 清空终端输出并恢复空闲状态。
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function clearTerminal() {
    terminalState.value = []
    terminalStatus.value = 'idle'
  }

  return { activeFile, activeFileId, clearTerminal, diffState, fileState, loadWorkspace, runTerminal, saveFile, selectFile, terminalState, terminalStatus, updateFileContent }
})

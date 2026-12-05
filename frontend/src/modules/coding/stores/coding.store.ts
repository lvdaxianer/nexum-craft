import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { getCodingWorkspace, runTerminalRequest, saveWorkspaceFile, type CodingFile, type DiffLine, type FileSaveStatus, type TerminalLine } from '../api'
import { codingFilesByWorkspace, diffFixtures, terminalFixtures } from '@/mock/fixtures/coding.fixture'

export const useCodingStore = defineStore('coding', () => {
  const workspaceId = shallowRef(isHttpApiMode ? '' : 'workspace-main')
  const fileState = shallowRef<CodingFile[]>(isHttpApiMode ? [] : codingFilesByWorkspace[workspaceId.value].map((file) => ({ ...file })))
  const activeFileId = shallowRef(isHttpApiMode ? '' : 'file-app')
  const terminalState = shallowRef<TerminalLine[]>(isHttpApiMode ? [] : terminalFixtures.map((line) => ({ ...line })))
  const diffState = shallowRef<DiffLine[]>(isHttpApiMode ? [] : diffFixtures.map((line) => ({ ...line })))
  const terminalStatus = shallowRef<'idle' | 'running' | 'success' | 'failed'>(isHttpApiMode ? 'idle' : 'success')
  const isLoading = shallowRef(false)
  const loadError = shallowRef('')
  let loadRun = 0

  const fileStateById = computed(() => new Map(fileState.value.map((file) => [file.id, file])))
  const activeFile = computed(() => fileStateById.value.get(activeFileId.value))

  /**
   * 加载工作区文件、终端和 Diff Mock 数据。
   * @param id 工作区标识
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  async function loadWorkspace(id: string) {
    if (workspaceId.value === id && fileState.value.length && loadRun > 0) return
    const currentRun = ++loadRun
    if (isHttpApiMode && workspaceId.value !== id) {
      fileState.value = []
      activeFileId.value = ''
      terminalState.value = []
      diffState.value = []
      terminalStatus.value = 'idle'
    }
    workspaceId.value = id
    isLoading.value = true
    loadError.value = ''
    try {
      const data = await getCodingWorkspace(id)
      if (currentRun !== loadRun) return
      fileState.value = data.files
      activeFileId.value = data.files.find((file) => file.kind === 'file')?.id || ''
      terminalState.value = data.terminalLines
      diffState.value = data.diffLines
    } catch (error) {
      if (currentRun === loadRun) loadError.value = error instanceof Error ? error.message : 'Coding 工作区加载失败，请重试。'
    } finally {
      if (currentRun === loadRun) isLoading.value = false
    }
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
    if (file?.content === undefined || file.saveStatus === 'saving') return false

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
    try {
      const output = await runTerminalRequest(workspaceId.value, command)
      terminalState.value = [...terminalState.value, ...output]
      terminalStatus.value = 'success'
    } catch (error) {
      terminalState.value = [...terminalState.value, { id: `terminal-${Date.now()}-error`, type: 'error', content: error instanceof Error ? error.message : '命令执行失败，请重试' }]
      terminalStatus.value = 'failed'
    }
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

  return { activeFile, activeFileId, clearTerminal, diffState, fileState, isLoading, loadError, loadWorkspace, runTerminal, saveFile, selectFile, terminalState, terminalStatus, updateFileContent }
})

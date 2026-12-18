import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { deleteWorkspaceFile, getCodingWorkspace, runTerminalRequest, saveWorkspaceFile, type CodingFile, type DiffLine, type FileSaveStatus, type TerminalLine } from '../api'
import { codingFilesByWorkspace, diffFixtures, terminalFixtures } from '@/mock/fixtures/coding.fixture'

export interface FileTreeNode {
  id: string
  name: string
  path: string
  kind: CodingFile['kind']
  binary?: boolean
  language?: string
  saveStatus?: FileSaveStatus
  children: FileTreeNode[]
}

/**
 * 判断相对路径是否落在 `.git/` 元数据目录内（前端防御性过滤，后端也不会返回）。
 * @param path 工作区相对路径
 * @return 是否属于 .git 元数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function isGitMetadataPath(path: string): boolean {
  return path.split('/').some((segment) => segment === '.git')
}

/**
 * 将扁平文件列表聚合成按路径嵌套的目录树；目录在前、同级按名称排序。
 * @param files 扁平文件列表
 * @return 嵌套文件树根节点列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
export function buildFileTree(files: CodingFile[]): FileTreeNode[] {
  const visible = files.filter((file) => !isGitMetadataPath(file.path))
  const nodeByPath = new Map<string, FileTreeNode>()
  const roots: FileTreeNode[] = []

  const ensureFolder = (path: string): FileTreeNode | null => {
    const existing = nodeByPath.get(path)
    if (existing) return existing
    const parentPath = path.split('/').slice(0, -1).join('/')
    const parent = parentPath ? ensureFolder(parentPath) : null
    if (parentPath && !parent) return null
    const node: FileTreeNode = { id: `dir:${path}`, name: path.split('/').pop() || path, path, kind: 'folder', children: [] }
    nodeByPath.set(path, node)
    if (parent) parent.children.push(node)
    else roots.push(node)
    return node
  }

  for (const file of visible.filter((item) => item.kind === 'folder')) {
    const folder = ensureFolder(file.path)
    if (folder && folder.id !== file.id) folder.id = file.id
  }

  for (const file of visible.filter((item) => item.kind === 'file')) {
    const parentPath = file.path.split('/').slice(0, -1).join('/')
    const parent = parentPath ? ensureFolder(parentPath) : null
    if (parentPath && !parent) continue
    const node: FileTreeNode = { ...file, children: [] }
    nodeByPath.set(file.path, node)
    if (parent) parent.children.push(node)
    else roots.push(node)
  }

  const sortLevel = (nodes: FileTreeNode[]) => {
    nodes.sort((a, b) => (a.kind === b.kind ? a.name.localeCompare(b.name) : a.kind === 'folder' ? -1 : 1))
    nodes.forEach((node) => sortLevel(node.children))
  }
  sortLevel(roots)
  return roots
}

export const useCodingStore = defineStore('coding', () => {
  const workspaceId = shallowRef(isHttpApiMode ? '' : 'workspace-main')
  const fileState = shallowRef<CodingFile[]>(isHttpApiMode ? [] : codingFilesByWorkspace[workspaceId.value].map((file) => ({ ...file })))
  const activeFileId = shallowRef(isHttpApiMode ? '' : 'file-app')
  const openTabs = shallowRef<string[]>(isHttpApiMode ? [] : ['file-app'])
  const terminalState = shallowRef<TerminalLine[]>(isHttpApiMode ? [] : terminalFixtures.map((line) => ({ ...line })))
  const diffState = shallowRef<DiffLine[]>(isHttpApiMode ? [] : diffFixtures.map((line) => ({ ...line })))
  const terminalStatus = shallowRef<'idle' | 'running' | 'success' | 'failed'>(isHttpApiMode ? 'idle' : 'success')
  const isLoading = shallowRef(false)
  const loadError = shallowRef('')
  let loadRun = 0

  const fileStateById = computed(() => new Map(fileState.value.map((file) => [file.id, file])))
  const activeFile = computed(() => fileStateById.value.get(activeFileId.value))
  const fileTree = computed(() => buildFileTree(fileState.value))
  const openTabFiles = computed(() => openTabs.value.map((id) => fileStateById.value.get(id)).filter((file): file is CodingFile => Boolean(file)))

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
      openTabs.value = []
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
      activeFileId.value = data.files.find((file) => file.kind === 'file' && !file.binary)?.id || ''
      openTabs.value = activeFileId.value ? [activeFileId.value] : []
      terminalState.value = data.terminalLines
      diffState.value = data.diffLines
    } catch (error) {
      if (currentRun === loadRun) loadError.value = error instanceof Error ? error.message : 'Coding 工作区加载失败，请重试。'
    } finally {
      if (currentRun === loadRun) isLoading.value = false
    }
  }

  /**
   * 选择一个可编辑文件并加入打开标签；切换文件前已编辑文件的未保存标识保留在草稿上。
   * @param id 文件标识
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-02
   */
  function selectFile(id: string) {
    const file = fileStateById.value.get(id)
    if (file?.kind !== 'file') return
    activeFileId.value = id
    if (!openTabs.value.includes(id)) openTabs.value = [...openTabs.value, id]
  }

  /**
   * 关闭一个打开标签；若关闭的是当前文件则切换到相邻标签，草稿与未保存标识继续保留。
   * @param id 文件标识
   * @return void
   * @author lvdaxianer@yeah.net
   * @date 2026-12-19
   */
  function closeTab(id: string) {
    const index = openTabs.value.indexOf(id)
    if (index < 0) return
    openTabs.value = openTabs.value.filter((tabId) => tabId !== id)
    if (activeFileId.value === id) {
      activeFileId.value = openTabs.value[Math.min(index, openTabs.value.length - 1)] || ''
    }
  }

  /**
   * 删除文件或目录：确认后调用删除 API，并移除节点及其子孙；被删除的打开标签一并关闭。
   * @param node 目标文件树节点
   * @return 是否删除成功
   * @author lvdaxianer@yeah.net
   * @date 2026-12-19
   */
  async function deleteNode(node: Pick<FileTreeNode, 'id' | 'path' | 'kind'>): Promise<boolean> {
    await deleteWorkspaceFile(workspaceId.value, node.id)
    const removedIds = new Set(
      fileState.value
        .filter((file) => file.id === node.id || (node.kind === 'folder' && (file.path === node.path || file.path.startsWith(`${node.path}/`))))
        .map((file) => file.id),
    )
    fileState.value = fileState.value.filter((file) => !removedIds.has(file.id))
    openTabs.value = openTabs.value.filter((tabId) => !removedIds.has(tabId))
    if (removedIds.has(activeFileId.value)) activeFileId.value = openTabs.value[openTabs.value.length - 1] || ''
    return true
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

  return { activeFile, activeFileId, clearTerminal, closeTab, deleteNode, diffState, fileState, fileTree, isLoading, loadError, loadWorkspace, openTabFiles, openTabs, runTerminal, saveFile, selectFile, terminalState, terminalStatus, updateFileContent }
})

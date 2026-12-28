import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { deleteWorkspaceFile, getCodingWorkspace, getWorkspaceFile, saveWorkspaceFile, type CodingFile, type DiffLine, type FileSaveStatus } from '../api'
import { codingFilesByWorkspace, diffFixtures } from '@/mock/fixtures/coding.fixture'
import { translate } from '@/i18n'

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
 * 判断路径中是否包含点开头的隐藏文件或隐藏目录（如 .git、.nexum、.env）。
 * @param path 工作区相对路径
 * @return 是否属于隐藏路径
 */
function isHiddenFilePath(path: string): boolean {
  return path.split('/').some((segment) => segment.startsWith('.'))
}

/**
 * 将扁平文件列表聚合成按路径嵌套的目录树；目录在前、同级按名称排序。
 * @param files 扁平文件列表
 * @return 嵌套文件树根节点列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
export function buildFileTree(files: CodingFile[]): FileTreeNode[] {
  const visible = files.filter((file) => !isHiddenFilePath(file.path))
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

function encodeFileId(path: string): string {
  const bytes = new TextEncoder().encode(path)
  let binary = ''
  bytes.forEach((byte) => { binary += String.fromCharCode(byte) })
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

function detectLanguage(name: string): string {
  const ext = name.split('.').pop()?.toLowerCase() ?? ''
  const map: Record<string, string> = {
    md: 'markdown', ts: 'typescript', tsx: 'typescript', js: 'javascript', jsx: 'javascript',
    vue: 'vue', json: 'json', html: 'html', css: 'css', scss: 'scss', py: 'python', java: 'java', yml: 'yaml', yaml: 'yaml',
  }
  return map[ext] ?? 'text'
}

export const useCodingStore = defineStore('coding', () => {
  const workspaceId = shallowRef(isHttpApiMode ? '' : 'workspace-main')
  const fileState = shallowRef<CodingFile[]>(isHttpApiMode ? [] : codingFilesByWorkspace[workspaceId.value].map((file) => ({ ...file })))
  const activeFileId = shallowRef(isHttpApiMode ? '' : 'file-app')
  const openTabs = shallowRef<string[]>(isHttpApiMode ? [] : ['file-app'])
    const diffState = shallowRef<DiffLine[]>(isHttpApiMode ? [] : diffFixtures.map((line) => ({ ...line })))
  const isLoading = shallowRef(false)
  const loadError = shallowRef('')
  let loadRun = 0

  const fileStateById = computed(() => new Map(fileState.value.map((file) => [file.id, file])))
  const activeFile = computed(() => fileStateById.value.get(activeFileId.value))
  const fileTree = computed(() => buildFileTree(fileState.value))
  const openTabFiles = computed(() => openTabs.value.map((id) => fileStateById.value.get(id)).filter((file): file is CodingFile => Boolean(file)))

  /**
   * 加载工作区文件与 Diff 数据。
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
      diffState.value = []
    }
    workspaceId.value = id
    isLoading.value = true
    loadError.value = ''
    try {
      const data = await getCodingWorkspace(id)
      if (currentRun !== loadRun) return
      const visibleFiles = data.files.filter((file) => !isHiddenFilePath(file.path))
      fileState.value = visibleFiles
      activeFileId.value = visibleFiles.find((file) => file.kind === 'file' && !file.binary)?.id || ''
      openTabs.value = activeFileId.value ? [activeFileId.value] : []
      diffState.value = data.diffLines
      if (activeFileId.value) await loadFileContent(activeFileId.value, currentRun)
    } catch (error) {
      if (currentRun === loadRun) loadError.value = error instanceof Error ? error.message : translate('cd.storeLoadFailed')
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
  async function selectFile(id: string) {
    const file = fileStateById.value.get(id)
    if (file?.kind !== 'file') return
    activeFileId.value = id
    if (!openTabs.value.includes(id)) openTabs.value = [...openTabs.value, id]
    await loadFileContent(id, loadRun)
  }

  /**
   * 只为当前编辑器加载一次正文，文件树和其它文件保持元数据状态。
   * @param id 文件标识
   * @param expectedRun 当前工作区加载序号
   * @return void
   */
  async function loadFileContent(id: string, expectedRun = loadRun) {
    if (!isHttpApiMode || expectedRun !== loadRun) return
    const file = fileStateById.value.get(id)
    if (!file || file.kind !== 'file' || file.binary || file.content !== undefined) return
    try {
      const loaded = await getWorkspaceFile(workspaceId.value, id)
      if (expectedRun !== loadRun) return
      fileState.value = fileState.value.map((item) => item.id === id
        ? { ...item, ...loaded, saveStatus: item.saveStatus || loaded.saveStatus || 'saved' }
        : item)
    } catch {
      if (expectedRun === loadRun) loadError.value = translate('cd.storeLoadFailed')
    }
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
   * 在工作区相对路径下新建空文件并保存到服务端，成功后打开该文件。
   * @param rawPath 相对工作区根目录的文件路径（支持多级目录，父目录由后端自动创建）
   * @return 新建的文件
   */
  async function createFile(rawPath: string): Promise<CodingFile> {
    const normalized = rawPath.trim().replace(/^\/+/, '')
    const segments = normalized.split('/')
    if (!normalized || segments.some((segment) => !segment || segment === '.' || segment === '..' || segment === '.git')) {
      throw new Error(translate('cd.invalidPath'))
    }
    const path = segments.join('/')
    if (fileState.value.some((file) => file.path === path)) throw new Error(translate('cd.pathExists', { path }))
    const name = segments[segments.length - 1]
    const draft: CodingFile = {
      id: encodeFileId(path),
      name,
      path,
      kind: 'file',
      language: detectLanguage(name),
      content: '',
      saveStatus: 'saved',
    }
    const saved = await saveWorkspaceFile(workspaceId.value, draft)
    const created: CodingFile = { ...draft, ...saved, saveStatus: 'saved' }
    fileState.value = [...fileState.value, created]
    selectFile(created.id)
    return created
  }

  /**
   * 上传资料后刷新磁盘文件列表，保留当前打开标签和未保存草稿。
   */
  async function refreshFiles(): Promise<void> {
    if (!workspaceId.value) return
    const data = await getCodingWorkspace(workspaceId.value)
    const drafts = fileState.value.filter((file) => file.saveStatus === 'unsaved' || file.saveStatus === 'failed')
    const draftPaths = new Set(drafts.map((file) => file.path))
    const cachedFiles = new Map(fileState.value.map((file) => [file.id, file]))
    const refreshedFiles = data.files
      .filter((file) => !isHiddenFilePath(file.path) && !draftPaths.has(file.path))
      .map((file) => {
        const cached = cachedFiles.get(file.id)
        return cached?.content !== undefined ? { ...file, content: cached.content } : file
      })
    fileState.value = [...refreshedFiles, ...drafts]
    openTabs.value = openTabs.value.filter((id) => fileStateById.value.has(id))
    if (activeFileId.value && !fileStateById.value.has(activeFileId.value)) activeFileId.value = openTabs.value[0] || ''
    if (activeFileId.value) await loadFileContent(activeFileId.value)
  }

  return { activeFile, activeFileId, closeTab, createFile, deleteNode, diffState, fileState, fileTree, isLoading, loadError, loadWorkspace, openTabFiles, openTabs, refreshFiles, saveFile, selectFile, updateFileContent }
})

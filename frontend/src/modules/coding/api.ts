import { apiClient } from '@/api'

export type CodingFileKind = 'file' | 'folder'
export type FileSaveStatus = 'saved' | 'unsaved' | 'saving' | 'failed'

/**
 * 工作区 Coding 文件契约。
 *
 * 文件树为相对工作区根目录的扁平列表（目录以 kind=folder 显式给出，path 为其完整相对路径），
 * 由前端聚合成嵌套树；后端不返回 `.git/` 元数据节点，文件正文由单文件接口按需返回。
 * 以下为前端按现有约定定义的客户端契约，以后端最终契约为准。
 */
export interface CodingFile {
  id: string
  name: string
  path: string
  kind: CodingFileKind
  language?: string
  content?: string
  binary?: boolean
  saveStatus?: FileSaveStatus
}

export interface TerminalLine {
  id: string
  type: 'command' | 'output' | 'success' | 'error'
  content: string
}

export interface DiffLine {
  type: 'context' | 'addition' | 'deletion'
  oldLine?: number
  newLine?: number
  content: string
}

export interface CodingWorkspaceResponse {
  files: CodingFile[]
  terminalLines: TerminalLine[]
  diffLines: DiffLine[]
}

/**
 * 获取工作区的 Coding 初始数据。
 * @param workspaceId 工作区标识
 * @return Coding 工作区数据
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function getCodingWorkspace(workspaceId: string): Promise<CodingWorkspaceResponse> {
  return apiClient.get<CodingWorkspaceResponse>(`/workspaces/${workspaceId}/coding`)
}

/**
 * 按文件标识读取工作区内单个文件正文。
 * @param workspaceId 工作区标识
 * @param fileId 服务端返回的文件标识
 * @return 文件元数据和正文
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
export function getWorkspaceFile(workspaceId: string, fileId: string): Promise<CodingFile> {
  return apiClient.get<CodingFile>(`/workspaces/${workspaceId}/files/${fileId}`)
}

/**
 * 保存工作区文件。
 * @param workspaceId 工作区标识
 * @param file 待保存文件
 * @return 保存后的文件
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function saveWorkspaceFile(workspaceId: string, file: CodingFile): Promise<CodingFile> {
  return apiClient.put<CodingFile, CodingFile>(`/workspaces/${workspaceId}/files/${file.id}`, file)
}

/**
 * 删除工作区文件或目录（目录由后端递归删除）。
 * @param workspaceId 工作区标识
 * @param fileId 文件或目录标识
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
export function deleteWorkspaceFile(workspaceId: string, fileId: string): Promise<void> {
  return apiClient.delete<void>(`/workspaces/${workspaceId}/files/${fileId}`)
}

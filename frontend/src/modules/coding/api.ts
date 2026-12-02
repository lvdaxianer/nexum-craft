import { apiClient } from '@/api'

export type CodingFileKind = 'file' | 'folder'
export type FileSaveStatus = 'saved' | 'unsaved' | 'saving' | 'failed'

export interface CodingFile {
  id: string
  name: string
  path: string
  kind: CodingFileKind
  language?: string
  content?: string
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
 * 执行工作区终端命令。
 * @param workspaceId 工作区标识
 * @param command 待执行命令
 * @return 终端输出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export function runTerminalRequest(workspaceId: string, command: string): Promise<TerminalLine[]> {
  return apiClient.post<TerminalLine[], { command: string }>(`/workspaces/${workspaceId}/terminal`, { command })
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

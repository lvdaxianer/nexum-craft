import { apiClient } from '@/api'
import { resolveNexumBaseUrl } from '@/api/nexum-url'
import { Nexum } from 'nexum-ai/client'
import { createChatProtocolAdapter } from 'nexum-ai/surface-adapter'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'

export interface SessionBindingRecord {
  projectId: string
  workspaceId: string
  scenario: 'qa' | 'delivery' | string
  sessionId: string
  textModelId: string
  multimodalModelId: string
  modelSnapshot: string
  lastEventSequence: number
  status: 'ACTIVE' | 'BROKEN' | 'ARCHIVED' | string
  sessionRoute: string
}

/** 读取工作区绑定的 Nexum 会话恢复信息。 */
export function getSessionBindingRequest(workspaceId: string): Promise<SessionBindingRecord> {
  return apiClient.get<SessionBindingRecord>(`/workspaces/${encodeURIComponent(workspaceId)}/session`)
}

export interface TerminalExecResult {
  output: string
  cwd: string
  exitCode: number
  truncated: boolean
}

export interface TerminalUploadResult {
  path: string
  size: number
}

/** 在工作区虚拟根沙箱内执行白名单终端命令。 */
export function execWorkspaceTerminalRequest(workspaceId: string, command: string, cwd: string): Promise<TerminalExecResult> {
  return apiClient.post<TerminalExecResult, { command: string; cwd: string }>(
    `/workspaces/${encodeURIComponent(workspaceId)}/terminal/exec`,
    { command, cwd },
  )
}

/** 上传文件到工作区终端当前目录。 */
export function uploadWorkspaceTerminalRequest(workspaceId: string, file: File, cwd: string): Promise<TerminalUploadResult> {
  const form = new FormData()
  form.append('file', file)
  form.append('cwd', cwd)
  return apiClient.post<TerminalUploadResult, FormData>(
    `/workspaces/${encodeURIComponent(workspaceId)}/terminal/upload`,
    form,
  )
}

/** 归档工作区会话，归档后平台代理拒绝新的 Runtime 操作。 */
export function archiveSessionRequest(workspaceId: string): Promise<SessionBindingRecord> {
  return apiClient.post<SessionBindingRecord>(`/workspaces/${encodeURIComponent(workspaceId)}/session/archive`)
}

/** 恢复已归档的工作区会话，恢复后桥接重新放行读写。 */
export function restoreSessionRequest(workspaceId: string): Promise<SessionBindingRecord> {
  return apiClient.post<SessionBindingRecord>(`/workspaces/${encodeURIComponent(workspaceId)}/session/restore`)
}

/** 创建工作区受控会话代理，Runtime 地址和令牌只存在于平台后端。 */
export function createSessionNexumAdapter(workspaceId: string): ChatProtocolAdapter {
  const baseUrl = resolveNexumBaseUrl(`/api/v1/workspaces/${encodeURIComponent(workspaceId)}/session/nexum`)
  const authenticatedFetch: typeof fetch = (input, init) => {
    const headers = new Headers(init?.headers)
    const token = apiClient.getAccessToken()
    if (token) headers.set('Authorization', `Bearer ${token}`)
    return fetch(input, { ...init, headers })
  }
  const client = Nexum.make({ baseUrl, fetch: authenticatedFetch })
  const adapter = createChatProtocolAdapter({ baseUrl, fetch: authenticatedFetch })
  return {
    ...adapter,
    sendMessage: async (input) => {
      await client.experimental.nexum.session.prompt({
        ...input,
        idempotencyKey: typeof globalThis.crypto?.randomUUID === 'function'
          ? globalThis.crypto.randomUUID()
          : `session-message-${Date.now()}`,
      })
    },
  }
}

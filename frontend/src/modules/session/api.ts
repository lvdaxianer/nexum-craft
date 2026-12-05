import { apiClient } from '@/api'
import { Nexum } from 'nexum-ai/client'
import { createChatProtocolAdapter } from 'nexum-ai/surface-adapter'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'

export interface SessionBindingRecord {
  projectId: string | number
  workspaceId: string | number
  scenario: 'qa' | 'delivery' | string
  sessionId: string
  textModelId: string | number
  multimodalModelId: string | number
  modelSnapshot: string
  lastEventSequence: number
  status: 'ACTIVE' | 'BROKEN' | 'ARCHIVED' | string
  sessionRoute: string
}

/** 读取工作区绑定的 Nexum 会话恢复信息。 */
export function getSessionBindingRequest(workspaceId: string): Promise<SessionBindingRecord> {
  return apiClient.get<SessionBindingRecord>(`/workspaces/${encodeURIComponent(workspaceId)}/session`)
}

/** 归档工作区会话，归档后平台代理拒绝新的 Runtime 操作。 */
export function archiveSessionRequest(workspaceId: string): Promise<SessionBindingRecord> {
  return apiClient.post<SessionBindingRecord>(`/workspaces/${encodeURIComponent(workspaceId)}/session/archive`)
}

/** 创建工作区受控会话代理，Runtime 地址和令牌只存在于平台后端。 */
export function createSessionNexumAdapter(workspaceId: string): ChatProtocolAdapter {
  const baseUrl = `/api/v1/workspaces/${encodeURIComponent(workspaceId)}/session/nexum`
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

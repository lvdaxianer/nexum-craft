import { apiClient } from '@/api'

export interface SessionBindingRecord {
  projectId: string | number
  workspaceId: string | number
  scenario: 'qa' | 'delivery' | string
  sessionId: string
  textModelId: string | number
  multimodalModelId: string | number
  modelSnapshot: string
  lastEventSequence: number
  sessionRoute: string
}

/** 读取工作区绑定的 Nexum 会话恢复信息。 */
export function getSessionBindingRequest(workspaceId: string): Promise<SessionBindingRecord> {
  return apiClient.get<SessionBindingRecord>(`/workspaces/${encodeURIComponent(workspaceId)}/session`)
}

import { apiClient } from '@/api'
import { resolveNexumBaseUrl } from '@/api/nexum-url'
import { createAuthenticatedChatAdapter, createAuthenticatedFetch } from '@/api/nexum-adapter'
import { Nexum } from 'nexum-ai/client'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { SourcePreparationRepository } from './source-preparation'

export interface SessionBindingRecord {
  projectId: string
  workspaceId: string
  scenario: 'qa' | 'delivery' | string
  sessionId: string
  textModelId: string
  multimodalModelId: string
  modelSnapshot: string
  lastEventSequence: number
  personalSkillVersion?: number | null
  status: 'ACTIVE' | 'BROKEN' | 'ARCHIVED' | string
  sessionRoute: string
  repositories: SourcePreparationRepository[]
}

/**
 * 读取工作区绑定的 Nexum 会话恢复信息；后台进度解析可传 skipGlobalLoading 避免顶部 Loading 闪烁。
 *
 * @param workspaceId 工作区标识
 * @param options 可选静默加载开关
 * @return 会话绑定信息
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function getSessionBindingRequest(
  workspaceId: string,
  options?: { skipGlobalLoading?: boolean },
): Promise<SessionBindingRecord> {
  return apiClient.get<SessionBindingRecord>(
    `/workspaces/${encodeURIComponent(workspaceId)}/session`,
    { skipGlobalLoading: options?.skipGlobalLoading },
  )
}

export interface WorkspacePersonalSkillSyncRecord {
  workspaceId: string
  fingerprint: string
  changed: boolean
  skillVersion: number
}

/**
 * 在打开工作区会话前，把当前用户的个人 Skill 对账到 Runtime。
 *
 * @param workspaceId - 工作区标识
 * @returns 工作区个人 Skill 同步结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function syncWorkspacePersonalSkillsRequest(workspaceId: string): Promise<WorkspacePersonalSkillSyncRecord> {
  return apiClient.post<{ workspaceId: string | number; fingerprint: string; changed: boolean; skillVersion?: number }>(
    `/workspaces/${encodeURIComponent(workspaceId)}/session/personal-skills/sync`,
  ).then((result) => ({ ...result, workspaceId: String(result.workspaceId), skillVersion: Number(result.skillVersion ?? 1) }))
}

export interface TerminalExecResult {
  output: string
  cwd: string
  exitCode: number
  truncated: boolean
}

/** 在工作区虚拟根沙箱内执行白名单终端命令。 */
export function execWorkspaceTerminalRequest(workspaceId: string, command: string, cwd: string): Promise<TerminalExecResult> {
  return apiClient.post<TerminalExecResult, { command: string; cwd: string }>(
    `/workspaces/${encodeURIComponent(workspaceId)}/terminal/exec`,
    { command, cwd },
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
  return createSessionAdapter(baseUrl)
}

/**
 * 创建快速会话使用的同源 Nexum adapter。
 * @param sessionId 快速会话标识
 * @return 已认证的 ChatSurface adapter
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function createQuickSessionNexumAdapter(sessionId: string): ChatProtocolAdapter {
  const baseUrl = resolveNexumBaseUrl(`/api/v1/sessions/${encodeURIComponent(sessionId)}/nexum`)
  return createSessionAdapter(baseUrl)
}

/**
 * 创建平台会话 adapter，并把 prompt 绑定到服务端会话路由。
 * @param baseUrl Nexum 会话代理地址
 * @return 已认证的 ChatSurface adapter
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function createSessionAdapter(baseUrl: string): ChatProtocolAdapter {
  const authenticatedFetch = createAuthenticatedFetch()
  const client = Nexum.make({ baseUrl, fetch: authenticatedFetch })
  const adapter = createAuthenticatedChatAdapter(baseUrl)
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

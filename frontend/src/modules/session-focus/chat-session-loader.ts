import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { translate } from '@/i18n'
import {
  createQuickSessionNexumAdapter,
  createSessionNexumAdapter,
  getSessionBindingRequest,
  syncWorkspacePersonalSkillsRequest,
} from '@/modules/session/api'
import { getQuickSessionRequest } from '@/modules/session/quick-session-api'
import { withQuickSessionAutoTitle } from '@/modules/session/quick-session-adapter'
import {
  markSourcePreparationSendFailure,
  readSourcePreparation,
  sendStoredSourcePreparation,
} from '@/modules/session/source-preparation'
import { useSessionStore } from '@/modules/session/stores/session.store'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import { withChatCompletionNotification } from '@/utils/chat-completion-notify'
import { formatFocusTarget, type MonitorTarget, type SessionMonitorKind } from './types'

export interface SessionChatLoaderOptions {
  fallbackTitle?: string
  wrapAdapter?: (adapter: ChatProtocolAdapter) => ChatProtocolAdapter
}

export interface ResolvedSessionChat {
  targetKey: string
  kind: SessionMonitorKind
  title: string
  chatSessionId: string
  adapter: ChatProtocolAdapter | null
  readOnly: boolean
  workbenchPath: string
  actionPath: string
}

export class SessionChatLoadError extends Error {
  /**
   * 创建面向用户的会话加载失败异常。
   *
   * @param message 安全用户可读错误信息
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  constructor(message: string) {
    super(message)
    this.name = 'SessionChatLoadError'
  }
}

const sourcePrepInFlight = new Set<string>()

/**
 * 按会话类型加载抽屉内原生聊天所需参数，严格对齐原工作台/快速会话页的 adapter 与 session-id 规则。
 *
 * @param target 会话目标（工作区或快速会话）
 * @param options 可选兜底标题与 adapter 包装器（如监控事件 tap）
 * @returns 解析后的原生聊天参数或只读状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function loadSessionChatTarget(
  target: MonitorTarget,
  options: SessionChatLoaderOptions = {},
): Promise<ResolvedSessionChat> {
  return target.kind === 'WORKSPACE' ? loadWorkspaceTarget(target, options) : loadQuickTarget(target, options)
}

/**
 * 加载工作区会话：先取绑定，同步个人 Skill 成功后再创建 adapter。
 *
 * @param target 工作区目标
 * @param options 加载选项
 * @returns 解析后的聊天参数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function loadWorkspaceTarget(
  target: Extract<MonitorTarget, { kind: 'WORKSPACE' }>,
  options: SessionChatLoaderOptions,
): Promise<ResolvedSessionChat> {
  const binding = await getSessionBindingRequest(target.workspaceId)
  const workspaceStore = useWorkspaceStore()
  const title = workspaceStore.getWorkspaceById(target.workspaceId)?.name
    || options.fallbackTitle
    || translate('sessionFocus.defaultWorkspaceTitle')
  const workbenchPath = `/workspaces/${target.workspaceId}/session`
  if (binding.status === 'ARCHIVED') {
    return {
      targetKey: formatFocusTarget(target), kind: 'WORKSPACE', title, chatSessionId: binding.sessionId,
      adapter: null, readOnly: true, workbenchPath, actionPath: workbenchPath,
    }
  }
  await syncWorkspacePersonalSkillsRequest(target.workspaceId)
  const rawAdapter = withChatCompletionNotification(createSessionNexumAdapter(target.workspaceId), { title: () => title })
  const adapter = options.wrapAdapter ? options.wrapAdapter(rawAdapter) : rawAdapter
  void sendInitialSourcePreparationOnce(target.workspaceId, binding.sessionId, adapter)
  return {
    targetKey: formatFocusTarget(target), kind: 'WORKSPACE', title, chatSessionId: binding.sessionId,
    adapter, readOnly: false, workbenchPath, actionPath: workbenchPath,
  }
}

/**
 * 加载独立快速会话：个人 Skill 同步返回 true 才放行，使用平台 session.id 作为 ChatSurface session-id。
 *
 * @param target 快速会话目标
 * @param options 加载选项
 * @returns 解析后的聊天参数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function loadQuickTarget(
  target: Extract<MonitorTarget, { kind: 'QUICK' }>,
  options: SessionChatLoaderOptions,
): Promise<ResolvedSessionChat> {
  const session = await getQuickSessionRequest(target.conversationSessionId)
  const sessionStore = useSessionStore()
  const actionPath = session.status === 'ARCHIVED'
    ? `/sessions/archive?session=${session.id}`
    : `/sessions?session=${session.id}`
  if (session.status === 'ARCHIVED') {
    return {
      targetKey: formatFocusTarget(target), kind: 'QUICK', title: session.title, chatSessionId: session.id,
      adapter: null, readOnly: true, workbenchPath: '', actionPath,
    }
  }
  const synced = await sessionStore.syncPersonalSkills(session.id)
  if (!synced) throw new SessionChatLoadError(translate('session.personalSkillSyncFailed'))
  const notifying = withChatCompletionNotification(createQuickSessionNexumAdapter(session.id), { title: () => session.title })
  const named = withQuickSessionAutoTitle(session.id, session, notifying)
  const adapter = options.wrapAdapter ? options.wrapAdapter(named) : named
  return {
    targetKey: formatFocusTarget(target), kind: 'QUICK', title: session.title, chatSessionId: session.id,
    adapter, readOnly: false, workbenchPath: '', actionPath,
  }
}

/**
 * 防并发重复发送工作区首次源准备消息（与工作台页面共享 localStorage 源准备记录与 PROCESSING 标记）。
 *
 * @param workspaceId 工作区标识
 * @param runtimeSessionId Runtime 会话 ID
 * @param adapter 聊天 adapter
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function sendInitialSourcePreparationOnce(
  workspaceId: string, runtimeSessionId: string, adapter: ChatProtocolAdapter,
): Promise<void> {
  if (!readSourcePreparation(workspaceId) || sourcePrepInFlight.has(workspaceId)) return
  sourcePrepInFlight.add(workspaceId)
  try {
    await sendStoredSourcePreparation(workspaceId, runtimeSessionId, (input) => adapter.sendMessage(input))
  } catch {
    markSourcePreparationSendFailure(workspaceId)
  } finally {
    sourcePrepInFlight.delete(workspaceId)
  }
}

import type { ChatMessageInput, ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import type { QuickSessionRecord } from './quick-session-api'
import { useSessionStore } from './stores/session.store'

/**
 * 把首条消息转换为默认会话标题，手动改名后不再覆盖（由 SessionChatPane 与全局会话抽屉共享）。
 *
 * @param sessionId 快速会话平台标识
 * @param current 加载时的会话记录
 * @param source 原始聊天 adapter
 * @returns 带自动命名能力的聊天 adapter
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function withQuickSessionAutoTitle(
  sessionId: string,
  current: QuickSessionRecord,
  source: ChatProtocolAdapter,
): ChatProtocolAdapter {
  return {
    ...source,
    sendMessage: async (input: ChatMessageInput) => {
      await source.sendMessage(input)
      await renameDefaultTitleIfNeeded(sessionId, current, input)
    },
  }
}

/**
 * 首条消息发送成功后执行默认标题自动命名；命名失败不影响已发出的消息。
 *
 * @param sessionId 快速会话平台标识
 * @param current 加载时的会话记录
 * @param input 已发送的消息输入
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function renameDefaultTitleIfNeeded(
  sessionId: string,
  current: QuickSessionRecord,
  input: ChatMessageInput,
): Promise<void> {
  const sessionStore = useSessionStore()
  const latest = sessionStore.getSessionById(sessionId) ?? current
  if (latest.titleSource !== 'DEFAULT' || latest.title !== '新会话' || !input.text.trim()) return
  const nextTitle = input.text.trim().replace(/\s+/g, ' ').slice(0, 48)
  try {
    await sessionStore.renameSession(sessionId, nextTitle)
  } catch {
    // 消息已经发送成功，自动命名失败不阻断聊天，保留默认标题供后续重试。
  }
}

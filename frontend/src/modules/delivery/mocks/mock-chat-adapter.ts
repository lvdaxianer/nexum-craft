import type {
  ChatEventSubscription,
  ChatHistoryRequest,
  ChatMessageInput,
  ChatProtocolAdapter,
  NexumEvent,
  NexumSession,
  NexumSkill,
} from 'nexum-ai/chat-surface'
import type { NexumMessage } from 'nexum-ai/protocol'

export type MockReplyProvider = (text: string) => string | readonly string[]

export interface MockChatAdapter extends ChatProtocolAdapter {
  /** 业务层注入 Agent 主动消息（如产物生成通知），同时进入历史与事件流。 */
  pushAssistantMessage(content: string): void
  /** 设置用户消息的脚本化回复。 */
  setReplyProvider(provider: MockReplyProvider): void
  destroy(): void
}

export interface MockChatAdapterOptions {
  sessionId: string
  replyDelayMs?: number
  initialMessages?: readonly NexumMessage[]
}

const DEMO_SKILLS: readonly NexumSkill[] = [
  { id: 'skill-requirement', name: '需求解析', description: '提炼目标、角色与范围', digest: 'demo', fileCount: 1, files: ['SKILL.md'], status: 'ready', diagnostics: [] },
  { id: 'skill-prd', name: 'PRD 生成', description: '生成可评审的产品需求文档', digest: 'demo', fileCount: 1, files: ['SKILL.md'], status: 'ready', diagnostics: [] },
  { id: 'skill-coding', name: '代码生成', description: '按 OpenSpec 实现代码变更', digest: 'demo', fileCount: 1, files: ['SKILL.md'], status: 'ready', diagnostics: [] },
]

/**
 * 创建交付工作台的本地演示适配器。
 *
 * 实现 ChatProtocolAdapter 全量接口，无需真实 Nexum Server 即可驱动
 * nexum-chat 组件；接入真实运行时时仅需替换为 createChatProtocolAdapter。
 *
 * @param options 会话标识与演示脚本配置
 * @returns 可注入 nexum-chat 的协议适配器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-04
 */
export function createMockChatAdapter(options: MockChatAdapterOptions): MockChatAdapter {
  const { sessionId, replyDelayMs = 120 } = options
  let sequence = 0
  let messageIndex = 0
  let status: 'idle' | 'running' = 'idle'
  let replyProvider: MockReplyProvider = () => '收到，我会把这条补充纳入当前阶段的对齐内容，并在生成产物时保留消息证据。'
  const messages: Array<{ index: number; message: NexumMessage }> = []
  const subscribers = new Set<(event: NexumEvent) => void>()
  const now = () => new Date().toISOString()

  const session: NexumSession = {
    id: sessionId,
    name: '需求会话',
    directory: '/data/nexum/workspace',
    status: 'idle',
    mode: 'build',
    createdAt: now(),
    updatedAt: now(),
  }

  function emit(type: NexumEvent['type'], data?: Record<string, unknown>): void {
    sequence += 1
    const event = {
      eventID: `evt-${sequence}`,
      runID: 'run-mock',
      type,
      sessionID: sessionId,
      sequence,
      occurredAt: now(),
      data,
    } as NexumEvent
    subscribers.forEach((push) => push(event))
  }

  function appendMessage(message: NexumMessage): void {
    messages.push({ index: messageIndex, message })
    messageIndex += 1
  }

  function delay(ms: number): Promise<void> {
    return new Promise((resolve) => setTimeout(resolve, ms))
  }

  async function* eventStream(subscription: ChatEventSubscription): AsyncIterable<NexumEvent> {
    const queue: NexumEvent[] = []
    let wake: (() => void) | null = null
    const push = (event: NexumEvent) => {
      queue.push(event)
      wake?.()
    }
    subscribers.add(push)
    try {
      while (true) {
        if (subscription.signal?.aborted) return
        const next = queue.shift()
        if (next) {
          yield next
          continue
        }
        await new Promise<void>((resolve) => {
          wake = resolve
          subscription.signal?.addEventListener('abort', () => resolve(), { once: true })
        })
        wake = null
      }
    } finally {
      subscribers.delete(push)
    }
  }

  for (const message of options.initialMessages ?? []) appendMessage(message)

  return {
    async loadHistory(_request: ChatHistoryRequest) {
      return { messages: [...messages], total: messages.length, hasMore: false, snapshotID: 'mock-snapshot' }
    },
    async loadState() {
      return {
        session: { ...session, status },
        canContinue: false,
        canCancel: status === 'running',
        pendingPermissions: [],
        pendingQuestions: [],
        lastSequence: sequence,
      }
    },
    subscribeEvents(subscription: ChatEventSubscription) {
      return eventStream(subscription)
    },
    async listSkills() {
      return DEMO_SKILLS
    },
    async sendMessage(input: ChatMessageInput) {
      appendMessage({ role: 'user', content: input.text })
      status = 'running'
      emit('session.started', {})
      const replies = replyProvider(input.text)
      const list = typeof replies === 'string' ? [replies] : replies
      for (const content of list) {
        await delay(replyDelayMs)
        appendMessage({ role: 'assistant', content })
        emit('assistant.text', { content })
      }
      status = 'idle'
      emit('session.completed', {})
    },
    pushAssistantMessage(content: string) {
      appendMessage({ role: 'assistant', content })
      emit('assistant.text', { content })
    },
    setReplyProvider(provider: MockReplyProvider) {
      replyProvider = provider
    },
    async replyPermission() {},
    async replyQuestion() {},
    async cancelQuestion() {},
    async cancelRun() {
      status = 'idle'
      emit('session.cancelled', {})
    },
    async continueRun() {},
    async setMode() {},
    async loadPermissionMode() {
      return { mode: 'full' as const, extraGrants: 0 }
    },
    async applyPermissionMode() {},
    async loadModel() {
      return 'deepseek-v4-pro'
    },
    destroy() {
      subscribers.clear()
    },
  }
}

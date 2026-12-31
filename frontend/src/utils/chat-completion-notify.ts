import type { ChatProtocolAdapter, NexumEvent } from 'nexum-ai/chat-surface'
import { translate } from '@/i18n'
import { sendSystemNotification } from './system-notify'
import { createNexumRunRecoveryTracker } from './nexum-recovery-events'

const ACTIVE_RUN_EVENTS = new Set<NexumEvent['type']>([
  'run.started',
  'model.attempt',
  'model.retry',
  'assistant.text',
  'tool.request',
])

const MAX_NOTIFIED_KEYS = 500
const notifiedRunKeys = new Set<string>()

export interface ChatCompletionNotificationOptions {
  title: string | (() => string)
  enabled?: () => boolean
}

function runResultFromEvent(event: NexumEvent): 'completed' | 'failed' | 'cancelled' | 'timeout' | null {
  const data = event.data as { result?: unknown } | undefined
  switch (event.type) {
    case 'run.settled':
      return data?.result === 'completed' || data?.result === 'failed' || data?.result === 'cancelled' || data?.result === 'timeout'
        ? data.result
        : null
    case 'run.completed':
    case 'session.completed':
      return 'completed'
    case 'run.failed':
    case 'session.failed':
      return 'failed'
    case 'run.timeout':
      return 'timeout'
    case 'run.cancelled':
    case 'session.cancelled':
      return 'cancelled'
    default:
      return null
  }
}

function rememberNotified(key: string): boolean {
  if (notifiedRunKeys.has(key)) return false
  notifiedRunKeys.add(key)
  if (notifiedRunKeys.size > MAX_NOTIFIED_KEYS) {
    const oldest = notifiedRunKeys.values().next().value
    if (oldest) notifiedRunKeys.delete(oldest)
  }
  return true
}

function inspectEvent(event: NexumEvent, activeRunIds: Set<string>, options: ChatCompletionNotificationOptions): void {
  if (ACTIVE_RUN_EVENTS.has(event.type) && event.runID) {
    activeRunIds.add(event.runID)
    return
  }

  const result = runResultFromEvent(event)
  if (!result) return

  const hadActiveRun = event.runID ? activeRunIds.delete(event.runID) : false
  const dedupeKey = event.runID || `${event.sessionID}:${event.occurredAt}:${result}`
  if (!hadActiveRun || !rememberNotified(dedupeKey)) return
  if (options.enabled && !options.enabled()) return

  const resolvedTitle = typeof options.title === 'function' ? options.title() : options.title
  if (result === 'cancelled') return

  const body = result === 'completed'
    ? translate('notify.taskCompleted')
    : result === 'timeout'
      ? translate('notify.taskTimeout')
      : translate('notify.taskFailed')

  sendSystemNotification({
    title: resolvedTitle,
    body,
    tag: `chat-run-${event.sessionID}-${event.runID || event.occurredAt}`,
  })
}

export function withChatCompletionNotification(
  adapter: ChatProtocolAdapter,
  options: ChatCompletionNotificationOptions,
): ChatProtocolAdapter {
  return {
    ...adapter,
    subscribeEvents(input) {
      const activeRunIds = new Set<string>()
      const recoveryTracker = createNexumRunRecoveryTracker()
      const stream = adapter.subscribeEvents(input)
      return (async function* () {
        for await (const event of stream) {
          if (!recoveryTracker.observe(event)) inspectEvent(event, activeRunIds, options)
          yield event
        }
      })()
    },
  }
}

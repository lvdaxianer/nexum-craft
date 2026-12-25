<script setup lang="ts">
import { computed, onBeforeUnmount, shallowRef, watch } from 'vue'
import type { ChatMessageInput, ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import { createQuickSessionNexumAdapter } from '../api'
import { getQuickSessionRequest, type QuickSessionRecord } from '../quick-session-api'
import { useSessionStore } from '../stores/session.store'
import { useI18n } from '@/i18n'
import { withChatCompletionNotification } from '@/utils/chat-completion-notify'

const { t } = useI18n()

interface Props {
  sessionId: string
  readOnly: boolean
}

const props = defineProps<Props>()
const sessionStore = useSessionStore()
const session = shallowRef<QuickSessionRecord | null>(null)
const adapter = shallowRef<ChatProtocolAdapter | null>(null)
const loading = shallowRef(false)
const errorMessage = shallowRef('')
let requestSerial = 0

const title = computed(() => session.value?.title ?? t('session.fallbackTitle'))

/**
 * 把首条消息转换为默认会话标题，手动改名后不再覆盖。
 * @param sessionId 会话标识
 * @param current 加载时的会话记录
 * @param source 原始聊天 adapter
 * @return 增强后的聊天 adapter
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function withAutoTitle(sessionId: string, current: QuickSessionRecord, source: ChatProtocolAdapter): ChatProtocolAdapter {
  return {
    ...source,
    sendMessage: async (input: ChatMessageInput) => {
      await source.sendMessage(input)
      const latest = sessionStore.getSessionById(sessionId) ?? current
      if (latest.titleSource === 'DEFAULT' && latest.title === '新会话' && input.text.trim()) {
        const nextTitle = input.text.trim().replace(/\s+/g, ' ').slice(0, 48)
        try {
          await sessionStore.renameSession(sessionId, nextTitle)
          session.value = sessionStore.getSessionById(sessionId) ?? { ...current, title: nextTitle, titleSource: 'AUTO' }
        } catch {
          // 消息已经发送成功，自动命名失败不阻断聊天。
        }
      }
    },
  }
}

/**
 * 加载当前会话并建立同源聊天连接。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function loadSession(): Promise<void> {
  const sessionId = props.sessionId
  const serial = ++requestSerial
  adapter.value = null
  errorMessage.value = ''
  session.value = null
  if (!sessionId) return
  loading.value = true
  try {
    const current = sessionStore.getSessionById(sessionId) ?? await getQuickSessionRequest(sessionId)
    if (serial !== requestSerial) return
    session.value = current
    if (!props.readOnly && current.status !== 'ARCHIVED') {
      const notifyingAdapter = withChatCompletionNotification(createQuickSessionNexumAdapter(sessionId), {
        title: () => title.value,
      })
      adapter.value = withAutoTitle(sessionId, current, notifyingAdapter)
    }
  } catch (error) {
    if (serial === requestSerial) errorMessage.value = error instanceof Error ? error.message : t('session.loadFailed')
  } finally {
    if (serial === requestSerial) loading.value = false
  }
}

/**
 * 重新加载聊天列。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function retry(): void {
  void loadSession()
}

watch(() => [props.sessionId, props.readOnly], loadSession, { immediate: true })
onBeforeUnmount(() => { requestSerial += 1 })
</script>

<template>
  <section class="session-chat-pane" data-testid="session-chat-pane" :aria-label="t('session.chatAria')">
    <header class="session-chat-pane__header">
      <div>
        <span class="eyebrow">CHAT</span>
        <h2>{{ title }}</h2>
      </div>
      <span v-if="props.readOnly" class="read-only-badge">{{ t('session.readOnlyBadge') }}</span>
    </header>

    <div class="session-chat-pane__body">
      <div v-if="loading" class="session-chat-pane__state" role="status">{{ t('session.opening') }}</div>
      <div v-else-if="errorMessage" class="session-chat-pane__state session-chat-pane__state--error" role="alert">
        <strong>{{ t('session.chatLoadFailed') }}</strong>
        <span>{{ errorMessage }}</span>
        <button type="button" @click="retry">{{ t('session.retry') }}</button>
      </div>
      <div v-else-if="!session" class="session-chat-pane__state" role="status">{{ t('session.selectToChat') }}</div>
      <div v-else-if="props.readOnly || session.status === 'ARCHIVED'" class="session-chat-pane__archived" data-testid="session-readonly" role="status">
        <span class="session-chat-pane__archived-icon" aria-hidden="true">□</span>
        <strong>{{ t('session.archivedTitle') }}</strong>
        <span>{{ t('session.archivedDesc') }}</span>
      </div>
      <AgentChatSurface v-else :session-id="session.id" :adapter="adapter ?? undefined" :title="session.title" />
    </div>
  </section>
</template>

<style lang="scss" scoped>
.session-chat-pane {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex-direction: column;
  background: var(--color-surface);
}

.session-chat-pane__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  min-height: 4.15rem;
  padding: 0.75rem 1.15rem;
  border-bottom: 1px solid var(--color-border);
}

.eyebrow { color: var(--color-accent); font-size: 0.64rem; font-weight: 900; letter-spacing: 0.14em; }
h2 { overflow: hidden; margin: 0.25rem 0 0; color: var(--color-text-primary); font-size: 1rem; text-overflow: ellipsis; white-space: nowrap; }
.read-only-badge { padding: 0.35rem 0.55rem; border-radius: var(--radius-pill); background: var(--color-fill-subtle); color: var(--color-text-muted); font-size: 0.68rem; font-weight: 750; }

.session-chat-pane__body {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  padding: 0.85rem;
}
.session-chat-pane__body :deep(.agent-chat-surface) { min-height: 0; flex: 1; }

.session-chat-pane__state,
.session-chat-pane__archived {
  display: grid;
  min-height: 12rem;
  flex: 1;
  place-items: center;
  align-content: center;
  gap: 0.6rem;
  padding: 2rem;
  border: 1px dashed var(--color-border-strong);
  border-radius: var(--radius-lg);
  color: var(--color-text-muted);
  font-size: 0.78rem;
  text-align: center;
}

.session-chat-pane__state strong,
.session-chat-pane__archived strong { color: var(--color-text-primary); font-size: 0.95rem; }
.session-chat-pane__state--error { color: var(--color-danger); }
.session-chat-pane__state--error span { color: var(--color-text-secondary); }
.session-chat-pane__state button { padding: 0.45rem 0.7rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); cursor: pointer; font: inherit; font-weight: 750; }
.session-chat-pane__archived-icon { color: var(--color-text-muted); font-size: 2rem; }

@media (max-width: 40rem) {
  .session-chat-pane__body { padding: 0.55rem; }
}
</style>

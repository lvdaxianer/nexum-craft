<script setup lang="ts">
import { computed, onBeforeUnmount, shallowRef, watch } from 'vue'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { createQuickSessionNexumAdapter } from '../api'
import { getQuickSessionRequest, type QuickSessionRecord } from '../quick-session-api'
import { useSessionStore } from '../stores/session.store'
import { useI18n } from '@/i18n'
import { withChatCompletionNotification } from '@/utils/chat-completion-notify'
import { withQuickSessionAutoTitle } from '../quick-session-adapter'
import { sessionRuntime } from '../session-runtime/session-runtime'

const { t } = useI18n()
const SESSION_RECOVERY_TIMEOUT_MS = 15_000

interface Props {
  sessionId: string
  readOnly: boolean
  composerDisabledHint?: string
  reloadToken: number
}

const props = defineProps<Props>()
const sessionStore = useSessionStore()
const session = shallowRef<QuickSessionRecord | null>(null)
const adapter = shallowRef<ChatProtocolAdapter | null>(null)
const loading = shallowRef(false)
const errorMessage = shallowRef('')
let requestSerial = 0
let runtimeKey = ''

const title = computed(() => sessionStore.getSessionById(props.sessionId)?.title ?? session.value?.title ?? t('session.fallbackTitle'))

/**
 * 将已加载的快速会话注册到共享聊天运行时。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function activateRuntimeTarget(): void {
  if (!session.value || !adapter.value || props.readOnly || session.value.status === 'ARCHIVED') return
  runtimeKey = `quick:${session.value.id}`
  sessionRuntime.activate({
    key: runtimeKey,
    sessionId: session.value.id,
    adapter: adapter.value,
    slotSelector: '#session-runtime-slot',
    title: session.value.title,
    readOnly: false,
    composerDisabledHint: props.composerDisabledHint,
  })
}

/**
 * 为快速会话元数据请求设置有限等待时间，并在结束时清理计时器。
 *
 * @param request 会话元数据请求
 * @param timeoutMs 最大等待时长
 * @returns 原请求结果或超时错误
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function withRecoveryTimeout<T>(request: Promise<T>, timeoutMs: number): Promise<T> {
  return new Promise((resolve, reject) => {
    const timer = window.setTimeout(() => reject(new Error(t('session.loadFailed'))), timeoutMs)
    request.then((value) => {
      window.clearTimeout(timer)
      resolve(value)
    }, (error: unknown) => {
      window.clearTimeout(timer)
      reject(error)
    })
  })
}

/**
 * 读取快速会话元数据，并为网络恢复提供超时边界。
 *
 * @param sessionId 快速会话标识
 * @returns 已加载的快速会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function loadSessionRecord(sessionId: string): Promise<QuickSessionRecord> {
  const cached = sessionStore.getSessionById(sessionId)
  return cached
    ? Promise.resolve(cached)
    : withRecoveryTimeout(getQuickSessionRequest(sessionId), SESSION_RECOVERY_TIMEOUT_MS)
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
  if (!sessionId) {
    session.value = null
    sessionRuntime.deactivate()
    return
  }
  loading.value = true
  try {
    const current = await loadSessionRecord(sessionId)
    if (serial !== requestSerial) return
    session.value = current
    if (props.readOnly || current.status === 'ARCHIVED') {
      sessionRuntime.deactivate()
    } else {
      const notifyingAdapter = withChatCompletionNotification(createQuickSessionNexumAdapter(sessionId), {
        title: () => title.value,
      })
      adapter.value = withQuickSessionAutoTitle(sessionId, current, notifyingAdapter)
      activateRuntimeTarget()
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

watch(() => [props.sessionId, props.readOnly, props.reloadToken], loadSession, { immediate: true })
watch(() => props.composerDisabledHint, () => activateRuntimeTarget())
onBeforeUnmount(() => {
  requestSerial += 1
})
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

    <div class="session-chat-pane__body" :aria-busy="loading">
      <div id="session-runtime-slot" class="session-chat-pane__runtime-slot" data-testid="session-runtime-slot"></div>
      <div v-if="loading" class="session-chat-pane__state session-chat-pane__state--overlay" role="status">{{ t('session.opening') }}</div>
      <div v-else-if="errorMessage" class="session-chat-pane__state session-chat-pane__state--error session-chat-pane__state--overlay" data-testid="session-chat-error" role="alert">
        <strong>{{ t('session.chatLoadFailed') }}</strong>
        <span>{{ errorMessage }}</span>
        <button type="button" data-testid="session-chat-retry" @click="retry">{{ t('session.retry') }}</button>
      </div>
      <div v-else-if="!session" class="session-chat-pane__state session-chat-pane__state--overlay" role="status">{{ t('session.selectToChat') }}</div>
      <div v-else-if="props.readOnly || session.status === 'ARCHIVED'" class="session-chat-pane__archived session-chat-pane__state--overlay" data-testid="session-readonly" role="status">
        <span class="session-chat-pane__archived-icon" aria-hidden="true">□</span>
        <strong>{{ t('session.archivedTitle') }}</strong>
        <span>{{ t('session.archivedDesc') }}</span>
      </div>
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
  position: relative;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  padding: 0.85rem;
}
.session-chat-pane__body :deep(.agent-chat-surface) { min-height: 0; flex: 1; }
.session-chat-pane__runtime-slot { display: flex; min-height: 0; flex: 1; flex-direction: column; }

.session-chat-pane__state--overlay {
  position: absolute;
  z-index: 1;
  inset: 0;
  min-height: 0;
  flex: none;
  background: color-mix(in srgb, var(--color-surface) 94%, transparent);
}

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

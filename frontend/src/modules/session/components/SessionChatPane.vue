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
const LOADING_OVERLAY_DELAY_MS = 150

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
let loadingTimer: ReturnType<typeof setTimeout> | undefined

/**
 * 清理尚未触发的加载遮罩定时器。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function clearLoadingTimer(): void {
  if (loadingTimer === undefined) return
  clearTimeout(loadingTimer)
  loadingTimer = undefined
}

/**
 * 延迟显示加载遮罩，缓存命中或快速完成的切换不闪遮罩。
 *
 * @param serial 当前加载请求序号，仅最新请求可触发遮罩
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function scheduleLoadingOverlay(serial: number): void {
  clearLoadingTimer()
  loadingTimer = setTimeout(() => {
    loadingTimer = undefined
    if (serial === requestSerial) loading.value = true
  }, LOADING_OVERLAY_DELAY_MS)
}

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
    manualReloadToken: props.reloadToken,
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
/**
 * 会话元数据就绪后绑定对应适配器并激活共享运行时目标。
 *
 * @param current 已解析的快速会话记录
 * @param serial 本次加载请求序号
 * @param sessionId 目标快速会话标识
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function applyLoadedSession(current: QuickSessionRecord, serial: number, sessionId: string): void {
  if (serial !== requestSerial) return
  session.value = current
  // 归档或只读会话不注册可交互运行时
  if (props.readOnly || current.status === 'ARCHIVED') {
    sessionRuntime.deactivate()
    return
  }
  const notifyingAdapter = withChatCompletionNotification(createQuickSessionNexumAdapter(sessionId), {
    title: () => title.value,
  })
  adapter.value = withQuickSessionAutoTitle(sessionId, current, notifyingAdapter)
  activateRuntimeTarget()
}

async function loadSession(): Promise<void> {
  const sessionId = props.sessionId
  const serial = ++requestSerial
  clearLoadingTimer()
  loading.value = false
  adapter.value = null
  errorMessage.value = ''
  if (!sessionId) {
    // 未选中会话时清空本地上下文并释放前台目标
    session.value = null
    sessionRuntime.deactivate()
    return
  }
  scheduleLoadingOverlay(serial)
  try {
    applyLoadedSession(await loadSessionRecord(sessionId), serial, sessionId)
  } catch (error) {
    // 仅最新请求写入错误，旧请求失败不干扰当前会话
    if (serial === requestSerial) errorMessage.value = error instanceof Error ? error.message : t('session.loadFailed')
  } finally {
    if (serial === requestSerial) {
      clearLoadingTimer()
      loading.value = false
    }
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
  clearLoadingTimer()
})
</script>

<template>
  <section class="session-chat-pane" data-testid="session-chat-pane" :aria-label="t('session.chatAria')">
    <header class="session-chat-pane__header">
      <div class="session-chat-pane__title">
        <span class="eyebrow">CHAT</span>
        <h2>{{ title }}</h2>
      </div>
      <div class="session-chat-pane__actions">
        <span v-if="props.readOnly" class="read-only-badge">{{ t('session.readOnlyBadge') }}</span>
        <slot name="actions" />
      </div>
    </header>

    <slot name="notice" />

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
  box-sizing: border-box;
  height: 4.75rem;
  min-height: 4.75rem;
  align-items: center;
  justify-content: space-between;
  gap: 1rem;
  padding: 0.7rem 1.15rem;
  border-bottom: 1px solid var(--color-border);
}

.session-chat-pane__title { min-width: 0; }
.session-chat-pane__actions { display: flex; flex: 0 0 auto; align-items: center; gap: 0.6rem; }
.eyebrow { display: block; color: var(--color-accent); font-size: 0.64rem; line-height: 1.2; font-weight: 900; letter-spacing: 0.14em; }
h2 { overflow: hidden; margin: 0.25rem 0 0; color: var(--color-text-primary); font-size: 1rem; line-height: 1.3; text-overflow: ellipsis; white-space: nowrap; }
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

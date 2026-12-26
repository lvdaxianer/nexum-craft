<script setup lang="ts">
import { onBeforeUnmount, shallowRef, watch } from 'vue'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { ElButton } from 'element-plus'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import { useI18n } from '@/i18n'
import { loadSessionChatTarget, type ResolvedSessionChat } from '../chat-session-loader'
import { getSessionProgressHub } from '../progress-hub-runtime'
import { parseFocusTarget } from '../types'

defineOptions({ name: 'SessionFocusChatView' })

const props = defineProps<{ targetKey: string }>()
const emit = defineEmits<{ loaded: [title: string] }>()

const { t } = useI18n()
const resolved = shallowRef<ResolvedSessionChat | null>(null)
const loading = shallowRef(false)
const errorMessage = shallowRef('')
let requestSerial = 0

watch(() => props.targetKey, () => { void loadSession() }, { immediate: true })
onBeforeUnmount(() => { requestSerial += 1 })

/**
 * 按当前 targetKey 解析会话并创建原生聊天视图状态；只保留最新一次加载结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function loadSession(): Promise<void> {
  const target = parseFocusTarget(props.targetKey)
  const serial = ++requestSerial
  resolved.value = null
  errorMessage.value = ''
  if (!target) {
    errorMessage.value = t('sessionFocus.loadFailed')
    return
  }
  loading.value = true
  try {
    const value = await loadSessionChatTarget(target, { wrapAdapter: wrapChatAdapter })
    if (serial !== requestSerial) return
    resolved.value = value
    emit('loaded', value.title)
  } catch (error) {
    if (serial === requestSerial) errorMessage.value = error instanceof Error ? error.message : t('sessionFocus.loadFailed')
  } finally {
    if (serial === requestSerial) loading.value = false
  }
}

/**
 * 给聊天 adapter 包一层事件 tap，让进度面板复用聊天已有的 SSE 流而不重复开流。
 *
 * @param adapter 原始会话聊天 adapter
 * @returns 带事件旁路的 adapter
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function wrapChatAdapter(adapter: ChatProtocolAdapter): ChatProtocolAdapter {
  return getSessionProgressHub().wrapAdapterWithTap(props.targetKey, adapter)
}

/**
 * 失败后重新加载当前目标会话。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function retryLoad(): void {
  void loadSession()
}
</script>

<template>
  <section class="session-focus-chat-view" :data-chat-target-key="props.targetKey">
    <div v-if="loading && !resolved" class="session-chat-state" role="status" aria-live="polite">
      <span>{{ t('sessionFocus.loading') }}</span>
    </div>
    <div v-else-if="errorMessage" class="session-chat-state session-chat-state--error" role="alert">
      <strong>{{ t('sessionFocus.loadFailed') }}</strong>
      <span>{{ errorMessage }}</span>
      <ElButton size="small" type="primary" plain @click="retryLoad">{{ t('session.retry') }}</ElButton>
    </div>
    <div v-else-if="resolved?.readOnly" class="session-chat-state" role="status">
      <strong>{{ t('session.archivedTitle') }}</strong>
      <span>{{ t('session.archivedDesc') }}</span>
      <RouterLink :to="resolved.actionPath" class="session-state-link">{{ t('sessionFocus.openAction') }}</RouterLink>
    </div>
    <div v-else-if="resolved && resolved.adapter" class="session-focus-chat-view__body">
      <AgentChatSurface
        :key="resolved.chatSessionId"
        :session-id="resolved.chatSessionId"
        :adapter="resolved.adapter"
        :title="resolved.title"
      />
    </div>
  </section>
</template>

<style lang="scss" scoped>
.session-focus-chat-view {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
  background: var(--color-surface);
}
.session-focus-chat-view__body { display: flex; min-width: 0; min-height: 0; flex: 1; }
.session-focus-chat-view__body > * { width: 100%; min-height: 0; flex: 1; }
.session-chat-state {
  display: grid;
  flex: 1;
  place-content: center;
  justify-items: center;
  gap: 0.6rem;
  padding: 2rem;
  color: var(--color-text-muted);
  font-size: 0.82rem;
  text-align: center;
}
.session-chat-state strong { color: var(--color-text-primary); font-size: 0.95rem; }
.session-chat-state--error { color: var(--color-danger); }
.session-state-link {
  padding: 0.4rem 0.85rem;
  border-radius: var(--radius-sm);
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-weight: 600;
  text-decoration: none;
}
</style>

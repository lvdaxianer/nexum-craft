<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { defineChatSurfaceElement, type ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import 'nexum-ai/chat-surface/styles.css'
import { useI18n } from '@/i18n'

interface Props {
  sessionId: string
  apiBaseUrl?: string
  adapter?: ChatProtocolAdapter
  title?: string
  theme?: 'light' | 'dark'
  showHeader?: boolean
  composerDisabledHint?: string
}

const props = withDefaults(defineProps<Props>(), {
  apiBaseUrl: '',
  title: '',
  theme: 'light',
  showHeader: false,
  composerDisabledHint: '',
})

const { locale, t } = useI18n()
const chatLocale = computed(() => (locale.value === 'en' ? 'en-US' : 'zh-CN'))

const elementRef = shallowRef<HTMLElement | null>(null)

defineChatSurfaceElement()

function syncComposerDisabledHint(): void {
  const element = elementRef.value
  if (!element) return
  ;(element as unknown as { composerDisabledHint?: string }).composerDisabledHint = props.composerDisabledHint || undefined
}

// adapter 只通过 :adapter.prop 绑定一次。nexum-chat 的 adapter setter 会重新 mount，
// 这里再次赋值会重复初始化 state/history/SSE，切换和并发页面下会迅速堆积连接。
watch([elementRef, () => props.composerDisabledHint], syncComposerDisabledHint, { immediate: true })
</script>

<template>
  <nexum-chat
    v-if="props.adapter"
    ref="elementRef"
    :adapter.prop="props.adapter"
    class="agent-chat-surface"
    :session-id="props.sessionId"
    :api-base-url="props.apiBaseUrl"
    :title="props.title"
    :theme="props.theme"
    :show-header="props.showHeader ? 'true' : 'false'"
    :composer-disabled-hint.prop="props.composerDisabledHint || undefined"
    :locale="chatLocale"
  ></nexum-chat>
  <div v-else class="agent-chat-surface__pending" role="status">{{ t('chat.connecting') }}</div>
</template>

<style lang="scss" scoped>
.agent-chat-surface {
  display: block;
  width: 100%;
  height: 100%;
  min-height: 0;
}

/* 聊天消息区由自身处理纵向滚动，避免手势串到页面滚动链。 */
.agent-chat-surface :deep(.nexum-chat-body) {
  touch-action: pan-y;
  overscroll-behavior-y: contain;
  overflow-anchor: none;
}

/* 历史消息使用真实高度，避免离屏消息重新物化时滚动高度突变。 */
.agent-chat-surface :deep(.nexum-chat-item) {
  content-visibility: visible;
}

.agent-chat-surface :deep(.nexum-chat-user-bubble) {
  padding: 7px 12px;
  line-height: 1.6;
}

.agent-chat-surface :deep(.nexum-chat-user-bubble p) {
  margin: 0;
}

.agent-chat-surface :deep(.nexum-chat-composer) {
  padding: 6px 12px 8px;
}

.agent-chat-surface :deep(.nexum-chat-composer-top) {
  padding: 4px 10px 0;
}

.agent-chat-surface :deep(.nexum-chat-composer-bar) {
  padding: 2px 10px 6px;
}

.agent-chat-surface :deep(.nexum-chat-task-timer) {
  margin-bottom: 6px;
  padding: 2px 10px;
}

.agent-chat-surface__pending {
  display: grid;
  min-height: 12rem;
  place-items: center;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  color: var(--color-text-muted);
  font-size: 0.78rem;
}
</style>

<script setup lang="ts">
import { onMounted, shallowRef, watchEffect } from 'vue'
import { defineChatSurfaceElement, type ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import 'nexum-ai/chat-surface/styles.css'

interface Props {
  sessionId: string
  apiBaseUrl?: string
  adapter?: ChatProtocolAdapter
  title?: string
  theme?: 'light' | 'dark'
  showHeader?: boolean
  locale?: string
}

const props = withDefaults(defineProps<Props>(), {
  apiBaseUrl: '',
  title: '',
  theme: 'light',
  showHeader: false,
  locale: 'zh-CN',
})

const elementRef = shallowRef<HTMLElement | null>(null)

onMounted(() => {
  defineChatSurfaceElement()
})

watchEffect(() => {
  const element = elementRef.value
  if (!element || !props.adapter) return
  ;(element as unknown as { adapter: ChatProtocolAdapter }).adapter = props.adapter
})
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
    :locale="props.locale"
  ></nexum-chat>
  <div v-else class="agent-chat-surface__pending" role="status">正在连接云端会话…</div>
</template>

<style lang="scss" scoped>
.agent-chat-surface {
  display: block;
  width: 100%;
  height: 100%;
  min-height: 0;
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

<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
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

function syncElementProperties(): void {
  const element = elementRef.value
  if (!element || !props.adapter) return
  ;(element as unknown as { adapter: ChatProtocolAdapter }).adapter = props.adapter
  ;(element as unknown as { composerDisabledHint?: string }).composerDisabledHint = props.composerDisabledHint || undefined
}

watch([elementRef, () => props.adapter, () => props.composerDisabledHint], syncElementProperties, { immediate: true })
onMounted(syncElementProperties)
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

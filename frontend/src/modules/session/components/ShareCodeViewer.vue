<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { CopyDocument } from '@element-plus/icons-vue'
import { useI18n } from '@/i18n'
import { highlightCodeLines, languageBadge, tryFormatJson, type CodeLanguage } from '../utils/share-preview'

const props = defineProps<{
  source: string
  language: CodeLanguage
  fileName?: string
  contentType?: string
  testId?: string
}>()

const { t } = useI18n()
const wrapLines = ref(true)
const formatJson = ref(false)
const copied = ref(false)
let copyTimer: ReturnType<typeof setTimeout> | undefined

const badge = computed(() => languageBadge(props.fileName ?? '', props.contentType ?? ''))
const formattedJson = computed(() => props.language === 'json' ? tryFormatJson(props.source) : null)
const canFormatJson = computed(() => formattedJson.value !== null && formattedJson.value !== props.source)
const displaySource = computed(() => formatJson.value && formattedJson.value !== null ? formattedJson.value : props.source)
const lines = computed(() => highlightCodeLines(displaySource.value, props.language))

async function copyContent(): Promise<void> {
  if (copyTimer) clearTimeout(copyTimer)
  try {
    await navigator.clipboard.writeText(displaySource.value)
    copied.value = true
    copyTimer = setTimeout(() => { copied.value = false }, 1800)
  } catch {
    copied.value = false
  }
}

onBeforeUnmount(() => { if (copyTimer) clearTimeout(copyTimer) })
</script>

<template>
  <div class="share-code" :data-testid="testId">
    <div class="share-code__bar">
      <div class="share-code__meta">
        <span class="share-code__badge">{{ badge }}</span>
        <span class="share-code__count">{{ t('publicShare.lineCount', { count: lines.length }) }}</span>
      </div>
      <div class="share-code__tools">
        <button
          v-if="canFormatJson"
          type="button"
          class="share-code__tool"
          :class="{ 'is-active': formatJson }"
          :aria-pressed="formatJson"
          data-testid="share-code-format-json"
          @click="formatJson = !formatJson"
        >{{ t('publicShare.formatJson') }}</button>
        <button
          type="button"
          class="share-code__tool"
          :class="{ 'is-active': wrapLines }"
          :aria-pressed="wrapLines"
          data-testid="share-code-wrap"
          @click="wrapLines = !wrapLines"
        >{{ t('publicShare.wrapLines') }}</button>
        <button
          type="button"
          class="share-code__tool"
          data-testid="share-code-copy"
          @click="copyContent"
        >
          <CopyDocument aria-hidden="true" />
          <span>{{ copied ? t('publicShare.copied') : t('publicShare.copyContent') }}</span>
        </button>
      </div>
    </div>
    <div class="share-code__scroll" :class="{ 'is-nowrap': !wrapLines }" data-testid="share-code-scroll">
      <div v-if="!source" class="share-code__empty">{{ t('publicShare.emptyFile') }}</div>
      <div v-else class="share-code__body">
        <div v-for="(line, index) in lines" :key="index" class="share-code__line">
          <span class="share-code__no" aria-hidden="true">{{ index + 1 }}</span>
          <!-- lineHtml 由 highlightCodeLines 逐 token 转义生成，不插入未转义 HTML。 -->
          <!-- eslint-disable-next-line vue/no-v-html -->
          <code class="share-code__text" v-html="line || ' '" />
        </div>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.share-code { border-top: 1px solid var(--color-border); background: var(--color-surface); }
.share-code__bar { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.6rem; padding: 0.6rem clamp(1rem, 4vw, 2rem); border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); }
.share-code__meta { display: flex; align-items: center; gap: 0.65rem; min-width: 0; }
.share-code__badge { padding: 0.2rem 0.5rem; border-radius: var(--radius-sm); background: var(--color-cool-soft); color: var(--color-cool); font-size: 0.66rem; font-weight: 800; letter-spacing: 0.04em; }
.share-code__count { color: var(--color-text-muted); font-size: 0.72rem; }
.share-code__tools { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; }
.share-code__tool { display: inline-flex; min-height: 1.75rem; align-items: center; gap: 0.3rem; padding: 0 0.55rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-text-secondary); cursor: pointer; font: inherit; font-size: 0.7rem; font-weight: 600; transition: border-color 150ms ease, color 150ms ease, background-color 150ms ease; }
.share-code__tool svg { width: 0.75rem; height: 0.75rem; }
.share-code__tool:hover { border-color: var(--color-accent-line); color: var(--color-accent); }
.share-code__tool.is-active { border-color: var(--color-accent-line); background: var(--color-accent-soft); color: var(--color-accent); }
.share-code__tool:focus-visible { outline: 2px solid var(--color-accent-line); outline-offset: 2px; }

.share-code__scroll { max-height: 72vh; overflow: auto; background: #fbfcfb; font-family: var(--font-mono); font-size: 0.8rem; line-height: 1.75; }
.share-code__body { padding: 0.85rem 0; }
.share-code__line { display: grid; grid-template-columns: 3.75rem minmax(0, 1fr); min-width: 100%; }
.share-code__no { position: sticky; left: 0; z-index: 1; padding: 0 0.85rem 0 0.5rem; border-right: 1px solid var(--color-border); background: #f3f6f3; color: var(--color-text-muted); font-size: 0.72rem; text-align: right; user-select: none; }
.share-code__text { display: block; min-width: 0; padding: 0 1.25rem 0 0.95rem; color: var(--color-text-primary); font-family: inherit; font-size: inherit; white-space: pre-wrap; overflow-wrap: anywhere; }
.is-nowrap .share-code__line { width: max-content; grid-template-columns: 3.75rem auto; }
.is-nowrap .share-code__text { white-space: pre; overflow-wrap: normal; }
.share-code__empty { padding: 3rem 1rem; color: var(--color-text-muted); font-size: 0.8rem; text-align: center; }

.share-code :deep(.tok-tag) { color: #1d4ed8; }
.share-code :deep(.tok-attr) { color: #0f766e; }
.share-code :deep(.tok-str) { color: #15803d; }
.share-code :deep(.tok-key) { color: #6d28d9; }
.share-code :deep(.tok-num) { color: #c2410c; }
.share-code :deep(.tok-kw) { color: #1d4ed8; font-weight: 600; }
.share-code :deep(.tok-com) { color: #8a968e; font-style: italic; }
</style>

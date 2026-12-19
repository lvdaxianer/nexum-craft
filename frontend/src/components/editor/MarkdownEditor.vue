<script setup lang="ts">
import { computed, nextTick, ref } from 'vue'
import { ElButton, ElInput, ElRadioButton, ElRadioGroup, ElTooltip, type InputInstance } from 'element-plus'
import { applyMarkdownAction, renderMarkdown, type MarkdownAction } from './markdown'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = withDefaults(defineProps<{
  modelValue: string
  placeholder?: string
  rows?: number
  disabled?: boolean
  maxlength?: number
}>(), {
  placeholder: '',
  rows: 13,
  disabled: false,
  maxlength: 20000,
})

const emit = defineEmits<{ 'update:modelValue': [value: string]; blur: [] }>()
const mode = ref<'edit' | 'preview'>('edit')
const textareaRef = ref<InputInstance>()
const previewHtml = computed(() => renderMarkdown(props.modelValue))

const toolbarActions: Array<{ action: MarkdownAction; label: string; text: string; testId: string }> = [
  { action: 'heading', get label() { return t('cp.mdHeading') }, text: 'H2', testId: 'md-action-heading' },
  { action: 'bold', get label() { return t('cp.mdBold') }, text: 'B', testId: 'md-action-bold' },
  { action: 'italic', get label() { return t('cp.mdItalic') }, text: 'I', testId: 'md-action-italic' },
  { action: 'ul', get label() { return t('cp.mdUl') }, get text() { return t('cp.mdUlText') }, testId: 'md-action-ul' },
  { action: 'ol', get label() { return t('cp.mdOl') }, get text() { return t('cp.mdOlText') }, testId: 'md-action-ol' },
  { action: 'quote', get label() { return t('cp.mdQuote') }, get text() { return t('cp.mdQuoteText') }, testId: 'md-action-quote' },
  { action: 'code', get label() { return t('cp.mdCode') }, text: '</>', testId: 'md-action-code' },
  { action: 'codeBlock', get label() { return t('cp.mdCodeBlock') }, get text() { return t('cp.mdCodeBlockText') }, testId: 'md-action-code-block' },
  { action: 'link', get label() { return t('cp.mdLink') }, get text() { return t('cp.mdLinkText') }, testId: 'md-action-link' },
]

function getNativeTextarea(): HTMLTextAreaElement | undefined {
  return textareaRef.value?.textarea
}

function runAction(action: MarkdownAction): void {
  if (props.disabled) return
  const textarea = getNativeTextarea()
  const start = textarea?.selectionStart ?? props.modelValue.length
  const end = textarea?.selectionEnd ?? props.modelValue.length
  const result = applyMarkdownAction(props.modelValue, start, end, action)
  emit('update:modelValue', result.text)
  void nextTick(() => {
    textarea?.focus()
    textarea?.setSelectionRange(result.selectionStart, result.selectionEnd)
  })
}

function onKeydown(event: Event | KeyboardEvent): void {
  if (!(event instanceof KeyboardEvent) || (!(event.metaKey || event.ctrlKey) || event.altKey)) return
  const key = event.key.toLowerCase()
  if (key === 'b' || key === 'i') {
    event.preventDefault()
    runAction(key === 'b' ? 'bold' : 'italic')
  }
}

function onBlur(): void {
  emit('blur')
}

function focus(): void {
  mode.value = 'edit'
  void nextTick(() => getNativeTextarea()?.focus())
}

defineExpose({ focus })
</script>

<template>
  <div class="markdown-editor" :class="{ 'markdown-editor--disabled': disabled }">
    <div class="markdown-editor__bar">
      <div class="markdown-editor__tools" role="toolbar" :aria-label="t('cp.mdToolbarAria')">
        <ElTooltip v-for="item in toolbarActions" :key="item.action" :content="item.label" :show-after="300" placement="top">
          <ElButton
            class="markdown-editor__tool"
            text
            size="small"
            :disabled="disabled || mode === 'preview'"
            :aria-label="item.label"
            :data-testid="item.testId"
            @mousedown.prevent
            @click="runAction(item.action)"
          >{{ item.text }}</ElButton>
        </ElTooltip>
      </div>
      <ElRadioGroup v-model="mode" size="small" :aria-label="t('cp.mdModeAria')">
        <ElRadioButton value="edit" data-testid="md-mode-edit">{{ t('cp.mdEdit') }}</ElRadioButton>
        <ElRadioButton value="preview" data-testid="md-mode-preview">{{ t('cp.mdPreview') }}</ElRadioButton>
      </ElRadioGroup>
    </div>
    <ElInput
      v-if="mode === 'edit'"
      ref="textareaRef"
      data-testid="prompt-content-input"
      class="markdown-editor__input"
      type="textarea"
      :model-value="modelValue"
      :rows="rows"
      :placeholder="placeholder || t('cp.mdPlaceholder')"
      :disabled="disabled"
      :maxlength="maxlength"
      resize="vertical"
      @update:model-value="emit('update:modelValue', $event)"
      @keydown="onKeydown"
      @blur="onBlur"
    />
    <div
      v-else
      class="markdown-editor__preview"
      :style="{ minHeight: `${rows * 1.55}rem` }"
      data-testid="md-preview"
    >
      <!-- eslint-disable-next-line vue/no-v-html -->
      <div v-if="modelValue.trim()" class="markdown-body" v-html="previewHtml" />
      <p v-else class="markdown-editor__empty">{{ t('cp.mdEmpty') }}</p>
    </div>
    <div class="markdown-editor__footer">
      <span>{{ t('cp.mdSupport') }}</span>
      <span>{{ modelValue.length }} / {{ maxlength }}</span>
    </div>
  </div>
</template>

<style lang="scss" scoped>
.markdown-editor {
  width: 100%;
  overflow: hidden;
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  transition: border-color 160ms ease;
}

.markdown-editor:focus-within { border-color: var(--color-accent); }
.markdown-editor--disabled { background: var(--color-surface-inset); opacity: 0.75; }

.markdown-editor__bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.25rem 0.5rem;
  padding: 0.35rem 0.45rem;
  border-bottom: 1px solid var(--color-border);
  background: var(--color-surface-inset);
}

.markdown-editor__bar :deep(.el-radio-group) { flex-shrink: 0; margin-left: auto; white-space: nowrap; }
.markdown-editor__tools { display: flex; flex-wrap: wrap; gap: 0; }
.markdown-editor__tool { min-width: 1.55rem; padding: 0 0.25rem; color: var(--color-text-secondary); font-size: 0.68rem; font-weight: 700; }
.markdown-editor__tool:hover:not(:disabled) { color: var(--color-accent); background: var(--color-accent-soft); }

.markdown-editor__input :deep(.el-textarea__inner) {
  border: 0;
  box-shadow: none;
  background: var(--color-surface);
  color: var(--color-text-primary);
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 0.78rem;
  line-height: 1.65;
}

.markdown-editor__preview {
  overflow-y: auto;
  padding: 0.85rem 1rem;
  background: var(--color-surface);
  font-size: 0.8rem;
  line-height: 1.7;
}

.markdown-editor__empty { margin: 0; color: var(--color-text-muted); }

.markdown-editor__footer {
  display: flex;
  justify-content: space-between;
  padding: 0.3rem 0.65rem;
  border-top: 1px solid var(--color-border);
  background: var(--color-surface-inset);
  color: var(--color-text-muted);
  font-size: 0.64rem;
}

.markdown-body :deep(h1),
.markdown-body :deep(h2),
.markdown-body :deep(h3),
.markdown-body :deep(h4) { margin: 0.85rem 0 0.4rem; color: var(--color-text-primary); line-height: 1.4; }
.markdown-body :deep(h1) { font-size: 1.15rem; }
.markdown-body :deep(h2) { font-size: 1rem; }
.markdown-body :deep(h3),
.markdown-body :deep(h4) { font-size: 0.9rem; }
.markdown-body :deep(p) { margin: 0.35rem 0; color: var(--color-text-secondary); }
.markdown-body :deep(ul),
.markdown-body :deep(ol) { margin: 0.35rem 0; padding-left: 1.35rem; color: var(--color-text-secondary); }
.markdown-body :deep(blockquote) { margin: 0.45rem 0; padding: 0.25rem 0.7rem; border-left: 3px solid var(--color-accent-line); background: var(--color-accent-soft); color: var(--color-text-secondary); }
.markdown-body :deep(code) { padding: 0.1rem 0.3rem; border-radius: 0.25rem; background: var(--color-fill); color: var(--color-text-primary); font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: 0.75rem; }
.markdown-body :deep(pre) { margin: 0.5rem 0; padding: 0.75rem; overflow-x: auto; border-radius: var(--radius-sm); background: var(--color-code-bg); }
.markdown-body :deep(pre code) { padding: 0; background: transparent; color: var(--color-code-text); line-height: 1.6; }
.markdown-body :deep(a) { color: var(--color-accent); text-decoration: underline; }
.markdown-body :deep(hr) { margin: 0.75rem 0; border: 0; border-top: 1px solid var(--color-border); }
</style>

<script setup lang="ts">
import { onMounted, shallowRef, watchEffect } from 'vue'
import { defineDiffViewer, type DiffInput, type DiffViewerElement } from 'dinghai-diff-viewer'
import 'dinghai-diff-viewer/style.css'

interface Props {
  input: DiffInput
  view?: 'unified' | 'split'
  theme?: 'inherited' | 'light' | 'dark' | 'system' | 'mixed'
}

const props = withDefaults(defineProps<Props>(), { view: 'unified', theme: 'light' })
const elementRef = shallowRef<DiffViewerElement | null>(null)

onMounted(() => {
  defineDiffViewer()
})

watchEffect(() => {
  const element = elementRef.value
  if (!element) return
  element.input = props.input
})
</script>

<template>
  <dinghai-diff-viewer ref="elementRef" class="diff-viewer" :theme="props.theme" :view="props.view"></dinghai-diff-viewer>
</template>

<style lang="scss" scoped>
.diff-viewer {
  --dinghai-diff-viewer-text: var(--color-text-primary);
  --dinghai-diff-viewer-text-muted: var(--color-text-muted);
  --dinghai-diff-viewer-border: var(--color-border);
  --dinghai-diff-viewer-focus: var(--color-accent);
  --dinghai-diff-viewer-surface: var(--color-surface);
  --dinghai-diff-viewer-surface-subtle: var(--color-surface-inset);
  --dinghai-diff-viewer-selected: var(--color-accent-soft);

  display: block;
  width: 100%;
  height: 100%;
  min-height: 0;
}
</style>

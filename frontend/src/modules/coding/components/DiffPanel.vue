<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { normalizeDiffInput, type DiffInput } from 'dinghai-diff-viewer'
import DiffViewer from '@/components/diff/DiffViewer.vue'
import { useCodingStore } from '../stores/coding.store'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()
const { activeFile, diffState } = storeToRefs(store)

const diffInput = computed<DiffInput>(() => {
  const oldContent = diffState.value
    .filter((line) => line.type !== 'addition')
    .map((line) => line.content)
    .join('\n')
  const newContent = diffState.value
    .filter((line) => line.type !== 'deletion')
    .map((line) => line.content)
    .join('\n')
  return normalizeDiffInput({
    type: 'content',
    files: [{ path: activeFile.value?.name ?? 'workspace-changes', oldContent, newContent }],
  })
})
</script>

<template>
  <section class="diff-panel panel-surface" aria-labelledby="diff-title">
    <div class="panel-heading"><div><span class="panel-kicker">CHANGESET / {{ props.workspaceId }}</span><h2 id="diff-title">变更预览</h2></div></div>
    <div class="diff-body">
      <DiffViewer :input="diffInput" theme="light" />
    </div>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.diff-panel { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.5rem; padding: 0.8rem 1rem; border-bottom: 1px solid var(--color-border); }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.1em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.9rem; }
.diff-body { display: flex; min-height: 0; flex: 1; overflow: auto; background: var(--color-surface); }
</style>

<script setup lang="ts">
import { storeToRefs } from 'pinia'
import { useCodingStore } from '../stores/coding.store'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()
const { diffState } = storeToRefs(store)
</script>

<template>
  <section class="diff-panel panel-surface" aria-labelledby="diff-title">
    <div class="panel-heading"><div><span class="panel-kicker">CHANGESET / {{ props.workspaceId }}</span><h2 id="diff-title">变更预览</h2></div><span class="diff-count">+1 −1</span></div>
    <div class="diff-body">
      <div v-for="(line, index) in diffState" :key="`${line.type}-${index}`" class="diff-line" :class="`is-${line.type}`"><span>{{ line.newLine || line.oldLine || '' }}</span><code>{{ line.type === 'addition' ? '+' : line.type === 'deletion' ? '−' : ' ' }} {{ line.content }}</code></div>
    </div>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.diff-panel { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.5rem; padding: 0.8rem 1rem; border-bottom: 1px solid var(--color-border); }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.1em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.9rem; }
.diff-count { color: var(--color-text-muted); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.65rem; }
.diff-body { min-height: 0; overflow: auto; padding: 0.65rem 0; background: var(--color-code-bg-raised); }
.diff-line { display: grid; grid-template-columns: 2.4rem minmax(0, 1fr); gap: 0.45rem; padding: 0.18rem 0.75rem; font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.7rem; line-height: 1.5; }
.diff-line > span { color: var(--color-code-muted); text-align: right; }
.diff-line code { overflow-wrap: anywhere; color: var(--color-code-text-dim); }
.diff-line.is-addition { background: var(--color-accent-soft); }
.diff-line.is-addition code { color: var(--color-accent); }
.diff-line.is-deletion { background: var(--color-danger-soft); }
.diff-line.is-deletion code { color: var(--color-danger); }
</style>

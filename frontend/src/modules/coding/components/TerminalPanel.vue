<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton } from 'element-plus'
import { useCodingStore } from '../stores/coding.store'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()
const { terminalState, terminalStatus } = storeToRefs(store)
const statusLabel = computed(() => ({ idle: '空闲', running: '执行中', success: '通过', failed: '失败' })[terminalStatus.value])
</script>

<template>
  <section class="terminal-panel panel-surface" aria-labelledby="terminal-title">
    <div class="panel-heading"><div><span class="panel-kicker">SHELL / {{ props.workspaceId }}</span><h2 id="terminal-title">终端</h2></div><div class="terminal-actions"><span class="terminal-status" :class="`is-${terminalStatus}`" role="status">{{ statusLabel }}</span><ElButton link @click="store.clearTerminal">清空</ElButton><ElButton class="terminal-run" :loading="terminalStatus === 'running'" @click="store.runTerminal()">运行</ElButton></div></div>
    <div class="terminal-body" aria-live="polite"><div v-if="!terminalState.length" class="terminal-empty">终端输出会显示在这里。</div><div v-for="line in terminalState" :key="line.id" class="terminal-line" :class="`is-${line.type}`">{{ line.content }}</div></div>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.terminal-panel { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.5rem; padding: 0.8rem 1rem; border-bottom: 1px solid var(--color-border); }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.1em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.9rem; }
.terminal-actions { display: flex; align-items: center; gap: 0.35rem; }
.terminal-actions :deep(.el-button) { font-size: 0.68rem; }
.terminal-actions :deep(.terminal-run) { min-height: 1.8rem; padding: 0 0.6rem; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); }
.terminal-status { color: var(--color-text-muted); font-size: 0.65rem; }
.terminal-status.is-success { color: var(--color-accent); }
.terminal-status.is-running { color: var(--color-warning); }
.terminal-status.is-failed { color: var(--color-danger); }
.terminal-body { min-height: 7rem; flex: 1; overflow: auto; padding: 0.8rem 1rem; background: var(--color-code-bg); color: var(--color-text-secondary); font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.7rem; line-height: 1.7; }
.terminal-line.is-command { color: var(--color-code-text); }
.terminal-line.is-success { color: var(--color-accent); }
.terminal-line.is-error { color: var(--color-danger); }
.terminal-empty { color: var(--color-text-muted); }
</style>

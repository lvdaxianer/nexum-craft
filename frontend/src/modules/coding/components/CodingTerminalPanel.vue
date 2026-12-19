<script setup lang="ts">
import WorkspaceTerminal from '../../session/components/WorkspaceTerminal.vue'

/**
 * Coding 模块终端面板：直接复用会话页的工作区终端（xterm + fit addon，
 * 走 /workspaces/{id}/terminal/exec 执行命令），避免重复实现终端交互逻辑。
 */
interface Props { workspaceId: string }
defineProps<Props>()
</script>

<template>
  <div class="coding-terminal-panel">
    <WorkspaceTerminal :workspace-id="workspaceId" />
  </div>
</template>

<style lang="scss" scoped>
.coding-terminal-panel { display: flex; min-width: 0; min-height: 0; flex: 1; }
.coding-terminal-panel > * { width: 100%; }
</style>

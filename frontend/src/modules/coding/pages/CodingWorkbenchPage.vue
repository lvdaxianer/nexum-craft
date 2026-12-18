<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import WorkbenchToolbar from '../components/WorkbenchToolbar.vue'
import WorkspaceFileTree from '../components/WorkspaceFileTree.vue'
import CodeEditorPane from '../components/CodeEditorPane.vue'
import AgentPanel from '../components/AgentPanel.vue'
import TerminalPanel from '../components/TerminalPanel.vue'
import DiffPanel from '../components/DiffPanel.vue'
import { useCodingStore } from '../stores/coding.store'
import { useWorkbenchLayout, workbenchPanels } from '../composables/useWorkbenchLayout'
import { ElButton } from 'element-plus'

const route = useRoute()
const codingStore = useCodingStore()
const layout = useWorkbenchLayout()
const { activePanel } = layout
const workspaceId = computed(() => String(route.params.id))

watch(workspaceId, (id) => codingStore.loadWorkspace(id), { immediate: true })

/**
 * 执行工作区检查并切换到终端面板。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function runChecks() {
  void codingStore.runTerminal('pnpm test')
  layout.selectRightPanel('terminal')
}

/**
 * 保存编辑器当前文件。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function saveFile() {
  void codingStore.saveFile()
}

/**
 * 重试加载当前 Coding 工作区。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function retryWorkspaceLoad() {
  void codingStore.loadWorkspace(workspaceId.value)
}
</script>

<template>
  <div v-if="workspaceId" class="coding-workbench" :data-active-panel="activePanel">
    <section class="workbench-heading">
      <div>
        <p class="workbench-heading__eyebrow">WORKSPACE EDITOR / NEXUM SESSION</p>
        <h1>工作区编辑器</h1>
        <p>在工作区根目录内完成文件编辑、保存与删除，终端与 Agent 面板作为辅助能力。</p>
      </div>
      <span class="workbench-heading__hint">桌面三栏 · 移动端面板切换</span>
    </section>

    <WorkbenchToolbar :workspace-id="workspaceId" @save="saveFile" @run="runChecks" />
    <p v-if="codingStore.isLoading" class="workbench-feedback" role="status">正在同步工作区文件…</p>
    <p v-if="codingStore.loadError" class="workbench-feedback workbench-feedback--error" role="alert">{{ codingStore.loadError }} <ElButton link type="primary" @click="retryWorkspaceLoad">重试</ElButton></p>

    <nav class="mobile-panel-tabs" aria-label="工作区编辑器面板切换" role="tablist">
      <button v-for="panel in workbenchPanels" :key="panel.id" :data-panel-tab="panel.id" type="button" role="tab" :aria-selected="activePanel === panel.id" @click="layout.selectPanel(panel.id)">{{ panel.label }}</button>
    </nav>

    <section class="workbench-grid" aria-label="工作区编辑器">
      <div class="panel-region panel-region--files" :class="{ 'is-mobile-active': activePanel === 'files' }"><WorkspaceFileTree :workspace-id="workspaceId" /></div>
      <div class="workbench-column workbench-column--editor">
        <div class="panel-region panel-region--editor" :class="{ 'is-mobile-active': activePanel === 'editor' }"><CodeEditorPane :workspace-id="workspaceId" /></div>
        <div class="panel-region panel-region--diff" :class="{ 'is-mobile-active': activePanel === 'diff' }"><DiffPanel :workspace-id="workspaceId" /></div>
      </div>
      <div class="workbench-column workbench-column--agent">
        <div class="panel-region panel-region--agent" :class="{ 'is-mobile-active': activePanel === 'agent' }"><AgentPanel :workspace-id="workspaceId" /></div>
        <div class="panel-region panel-region--terminal" :class="{ 'is-mobile-active': activePanel === 'terminal' }"><TerminalPanel :workspace-id="workspaceId" /></div>
      </div>
    </section>
  </div>
</template>

<style lang="scss" scoped>
.coding-workbench { display: grid; min-width: 0; min-height: calc(100vh - 7.5rem); gap: 1rem; }
.workbench-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.workbench-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.workbench-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.8rem, 4vw, 2.7rem); letter-spacing: -0.07em; }
.workbench-heading p:last-child { margin: 0.6rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }
.workbench-heading__hint { color: var(--color-text-muted); font-size: 0.68rem; }
.workbench-feedback { margin: 0; padding: 0.6rem 0.8rem; border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.72rem; }
.workbench-feedback--error { border-color: var(--color-danger-line); background: var(--color-danger-soft); color: var(--color-danger); }
.workbench-feedback .el-button { margin-left: 0.45rem; border: 0; background: transparent; color: inherit; cursor: pointer; font-weight: 800; text-decoration: underline; }
.workbench-grid { display: grid; min-height: 0; grid-template-columns: minmax(12rem, 0.72fr) minmax(28rem, 1.7fr) minmax(19rem, 1fr); gap: 0.75rem; }
.panel-region, .workbench-column { min-width: 0; min-height: 0; }
.panel-region { display: flex; }
.panel-region > * { width: 100%; }
.workbench-column { display: grid; gap: 0.75rem; }
.workbench-column--editor { grid-template-rows: minmax(22rem, 1fr) minmax(10rem, 0.38fr); }
.workbench-column--agent { grid-template-rows: minmax(22rem, 1fr) minmax(10rem, 0.46fr); }
.mobile-panel-tabs { display: none; }
@media (max-width: 72rem) {
  .coding-workbench { min-height: 0; }
  .workbench-grid { grid-template-columns: minmax(12rem, 0.65fr) minmax(0, 1.65fr); }
  .workbench-column--agent { grid-column: 1 / -1; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); grid-template-rows: minmax(18rem, 1fr); }
}
@media (max-width: 40rem) {
  .workbench-heading { align-items: stretch; flex-direction: column; }
  .workbench-heading__hint { align-self: flex-start; }
  .mobile-panel-tabs { display: grid; grid-template-columns: repeat(5, minmax(0, 1fr)); gap: 0.25rem; padding: 0.25rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
  .mobile-panel-tabs button { min-height: 2.3rem; padding: 0.25rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.62rem; }
  .mobile-panel-tabs button[aria-selected='true'] { background: var(--color-accent-soft); color: var(--color-accent); font-weight: 800; }
  .workbench-grid { display: block; }
  .workbench-column { display: contents; }
  .panel-region { display: none; min-height: 28rem; }
  .panel-region.is-mobile-active { display: flex; }
}
</style>

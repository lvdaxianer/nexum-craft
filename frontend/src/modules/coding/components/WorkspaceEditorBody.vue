<script setup lang="ts">
import { nextTick, ref, watch } from 'vue'
import WorkspaceFileTree from './WorkspaceFileTree.vue'
import CodeEditorPane from './CodeEditorPane.vue'
import DiffPanel from './DiffPanel.vue'
import CodingTerminalPanel from './CodingTerminalPanel.vue'
import { useCodingStore } from '../stores/coding.store'

/**
 * 工作区编辑器主体：文件树 + Monaco 编辑区（多标签）+ 变更预览 + 可折叠终端面板（IDE 三栏布局）。
 * 编辑器抽屉与 /workspaces/:id/coding 深链页共用本组件，避免两份逻辑。
 */
interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()

watch(() => props.workspaceId, (id) => {
  if (id) void store.loadWorkspace(id)
}, { immediate: true })

const editorPaneRef = ref<InstanceType<typeof CodeEditorPane> | null>(null)

/** 终端面板默认收起，避免挤占编辑区；展开时形成 左树 | 中编辑 | 右终端 三栏。 */
const isTerminalOpen = ref(false)

/**
 * 外部触发 Monaco 重新布局（抽屉打开动画完成、全屏切换后调用）。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function relayout() {
  editorPaneRef.value?.relayout()
}

/**
 * 展开/折叠终端面板，尺寸变化落定后重新布局 Monaco。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
async function toggleTerminal() {
  isTerminalOpen.value = !isTerminalOpen.value
  await nextTick()
  relayout()
}

defineExpose({ relayout })
</script>

<template>
  <section class="editor-body-grid" :class="{ 'is-terminal-open': isTerminalOpen }" :data-workspace-id="props.workspaceId" aria-label="工作区编辑器主体">
    <div class="editor-body-grid__tree"><WorkspaceFileTree :workspace-id="props.workspaceId" /></div>
    <div class="editor-body-grid__main">
      <div class="editor-body-grid__actions">
        <button
          type="button"
          class="editor-body-grid__terminal-toggle"
          data-testid="terminal-toggle"
          :aria-pressed="isTerminalOpen"
          @click="toggleTerminal"
        >⌨ 终端</button>
      </div>
      <div class="editor-body-grid__editor"><CodeEditorPane ref="editorPaneRef" :workspace-id="props.workspaceId" /></div>
      <div class="editor-body-grid__diff"><DiffPanel :workspace-id="props.workspaceId" /></div>
    </div>
    <aside v-if="isTerminalOpen" class="editor-body-grid__terminal" data-testid="editor-terminal-panel" aria-label="终端面板">
      <div class="editor-body-grid__terminal-head">
        <span class="editor-body-grid__terminal-title">终端</span>
        <button type="button" class="editor-body-grid__terminal-close" data-testid="terminal-close" aria-label="关闭终端面板" @click="toggleTerminal">✕</button>
      </div>
      <div class="editor-body-grid__terminal-body"><CodingTerminalPanel :workspace-id="props.workspaceId" /></div>
    </aside>
  </section>
</template>

<style lang="scss" scoped>
.editor-body-grid { display: grid; min-width: 0; min-height: 0; height: 100%; grid-template-columns: minmax(13rem, 0.55fr) minmax(0, 1.65fr); gap: 0.75rem; }
.editor-body-grid.is-terminal-open { grid-template-columns: minmax(13rem, 0.55fr) minmax(0, 1.65fr) minmax(18rem, 22rem); }
.editor-body-grid__tree, .editor-body-grid__editor, .editor-body-grid__diff { display: flex; min-width: 0; min-height: 0; }
.editor-body-grid__tree > *, .editor-body-grid__editor > *, .editor-body-grid__diff > * { width: 100%; }
.editor-body-grid__main { display: grid; min-width: 0; min-height: 0; grid-template-rows: auto minmax(16rem, 1fr) minmax(9rem, 0.34fr); gap: 0.75rem; }
.editor-body-grid__actions { display: flex; justify-content: flex-end; }
.editor-body-grid__terminal-toggle { padding: 0.3rem 0.75rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.7rem; font-weight: 800; }
.editor-body-grid__terminal-toggle:hover, .editor-body-grid__terminal-toggle[aria-pressed='true'] { border-color: var(--color-accent); color: var(--color-accent); }
.editor-body-grid__terminal { display: flex; min-width: 0; min-height: 0; flex-direction: column; gap: 0.5rem; padding: 0.6rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.editor-body-grid__terminal-head { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }
.editor-body-grid__terminal-title { color: var(--color-text-muted); font-size: 0.62rem; font-weight: 800; letter-spacing: 0.12em; text-transform: uppercase; }
.editor-body-grid__terminal-close { padding: 0.15rem 0.45rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.72rem; }
.editor-body-grid__terminal-close:hover { background: var(--color-danger-soft); color: var(--color-danger); }
.editor-body-grid__terminal-body { display: flex; min-width: 0; min-height: 0; flex: 1; }
.editor-body-grid__terminal-body > * { width: 100%; }
@media (max-width: 48rem) {
  .editor-body-grid, .editor-body-grid.is-terminal-open { grid-template-columns: minmax(0, 1fr); grid-template-rows: minmax(10rem, 0.4fr) minmax(0, 1fr) auto; }
  .editor-body-grid__main { grid-template-rows: auto minmax(14rem, 1fr) minmax(8rem, 0.3fr); }
  .editor-body-grid__terminal { min-height: 14rem; }
}
</style>

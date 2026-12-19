<script setup lang="ts">
import { ref, watch } from 'vue'
import WorkspaceFileTree from './WorkspaceFileTree.vue'
import CodeEditorPane from './CodeEditorPane.vue'
import DiffPanel from './DiffPanel.vue'
import { useCodingStore } from '../stores/coding.store'

/**
 * 工作区编辑器主体：文件树 + Monaco 编辑区（多标签）+ 变更预览。
 * 编辑器抽屉与 /workspaces/:id/coding 深链页共用本组件，避免两份逻辑。
 */
interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()

watch(() => props.workspaceId, (id) => {
  if (id) void store.loadWorkspace(id)
}, { immediate: true })

const editorPaneRef = ref<InstanceType<typeof CodeEditorPane> | null>(null)

/**
 * 外部触发 Monaco 重新布局（抽屉打开动画完成、全屏切换后调用）。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function relayout() {
  editorPaneRef.value?.relayout()
}

defineExpose({ relayout })
</script>

<template>
  <section class="editor-body-grid" :data-workspace-id="props.workspaceId" aria-label="工作区编辑器主体">
    <div class="editor-body-grid__tree"><WorkspaceFileTree :workspace-id="props.workspaceId" /></div>
    <div class="editor-body-grid__main">
      <div class="editor-body-grid__editor"><CodeEditorPane ref="editorPaneRef" :workspace-id="props.workspaceId" /></div>
      <div class="editor-body-grid__diff"><DiffPanel :workspace-id="props.workspaceId" /></div>
    </div>
  </section>
</template>

<style lang="scss" scoped>
.editor-body-grid { display: grid; min-width: 0; min-height: 0; height: 100%; grid-template-columns: minmax(13rem, 0.55fr) minmax(0, 1.65fr); gap: 0.75rem; }
.editor-body-grid__tree, .editor-body-grid__editor, .editor-body-grid__diff { display: flex; min-width: 0; min-height: 0; }
.editor-body-grid__tree > *, .editor-body-grid__editor > *, .editor-body-grid__diff > * { width: 100%; }
.editor-body-grid__main { display: grid; min-width: 0; min-height: 0; grid-template-rows: minmax(16rem, 1fr) minmax(9rem, 0.34fr); gap: 0.75rem; }
@media (max-width: 48rem) {
  .editor-body-grid { grid-template-columns: minmax(0, 1fr); grid-template-rows: minmax(10rem, 0.4fr) minmax(0, 1fr); }
  .editor-body-grid__main { grid-template-rows: minmax(14rem, 1fr) minmax(8rem, 0.3fr); }
}
</style>

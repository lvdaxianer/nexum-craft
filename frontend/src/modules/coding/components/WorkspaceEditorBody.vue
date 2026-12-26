<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import WorkspaceFileTree from './WorkspaceFileTree.vue'
import CodeEditorPane from './CodeEditorPane.vue'
import DiffPanel from './DiffPanel.vue'
import CodingTerminalPanel from './CodingTerminalPanel.vue'
import WorkspaceMaterialUpload from '@/modules/workspace/components/WorkspaceMaterialUpload.vue'
import WorkspaceSyncStatusPanel from '@/modules/workspace/components/WorkspaceSyncStatusPanel.vue'
import { useCodingStore } from '../stores/coding.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

/**
 * 工作区编辑器主体：左侧可折叠文件树 + 中间 Monaco 编辑区（多标签）+ 右侧工具抽屉（变更预览 / 终端）。
 * 编辑器抽屉与 /workspaces/:id/coding 深链页共用本组件，避免两份逻辑。
 */
interface Props { workspaceId: string }
const props = defineProps<Props>()
const emit = defineEmits<{ openVersions: [] }>()
const store = useCodingStore()

watch(() => props.workspaceId, (id) => {
  if (id) void store.loadWorkspace(id)
}, { immediate: true })

const editorPaneRef = ref<InstanceType<typeof CodeEditorPane> | null>(null)

type DockPanel = 'diff' | 'terminal' | 'upload' | 'sync'

const isTreeVisible = ref(true)
const activeDockPanel = ref<DockPanel | null>(null)
const hasOpenedTerminal = ref(false)
const dockTitle = computed(() => {
  const titles: Record<DockPanel, string> = { get diff() { return t('cd.dockDiff') }, get terminal() { return t('cd.dockTerminal') }, get upload() { return t('cd.dockUpload') }, get sync() { return t('cd.dockSync') } }
  return activeDockPanel.value ? titles[activeDockPanel.value] : ''
})

function openDock(panel: DockPanel) {
  activeDockPanel.value = panel
  if (panel === 'terminal') hasOpenedTerminal.value = true
}

function openUploadPanel() {
  openDock('upload')
  void nextTick().then(relayout)
}

async function handleUploaded() {
  try {
    await store.refreshFiles()
  } catch {
    // 上传已成功，文件树下次手动加载时会重新同步
  }
}

/**
 * 外部触发 Monaco 重新布局（抽屉打开动画完成、全屏切换或面板折叠后调用）。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function relayout() {
  editorPaneRef.value?.relayout()
}

/**
 * 展开或收起右侧工具抽屉；再次点击当前已激活的面板按钮时收起抽屉。
 * 终端首次展开后保持挂载，切换变更预览时仅隐藏，避免丢失命令历史。
 * @param panel 目标面板
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
async function toggleDock(panel: DockPanel) {
  activeDockPanel.value = activeDockPanel.value === panel ? null : panel
  if (activeDockPanel.value === 'terminal') hasOpenedTerminal.value = true
  await nextTick()
  relayout()
}

/**
 * 关闭右侧工具抽屉并重新布局 Monaco。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
async function closeDock() {
  activeDockPanel.value = null
  await nextTick()
  relayout()
}

/**
 * 展开或折叠左侧文件树，为编辑区和 Diff 视图让出横向空间。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
async function toggleTree() {
  isTreeVisible.value = !isTreeVisible.value
  await nextTick()
  relayout()
}

defineExpose({ relayout })
</script>

<template>
  <section
    class="editor-body-grid"
    :class="{
      'is-tree-collapsed': !isTreeVisible,
      'is-dock-open': activeDockPanel !== null,
      'is-terminal-open': activeDockPanel === 'terminal',
    }"
    :data-workspace-id="props.workspaceId"
    :aria-label="t('cd.editorBodyAria')"
  >
    <div v-if="isTreeVisible" class="editor-body-grid__tree"><WorkspaceFileTree :workspace-id="props.workspaceId" @upload="openUploadPanel" /></div>
    <div class="editor-body-grid__main">
      <div class="editor-body-grid__actions">
        <div class="editor-body-grid__actions-left">
          <button
            type="button"
            class="editor-body-grid__action"
            data-testid="file-tree-toggle"
            :aria-pressed="isTreeVisible"
            @click="toggleTree"
          >{{ t('cd.fileTreeToggle') }}</button>
          <button
            type="button"
            class="editor-body-grid__action"
            data-testid="upload-toggle"
            :aria-pressed="activeDockPanel === 'upload'"
            @click="toggleDock('upload')"
          >{{ t('cd.uploadToggle') }}</button>
          <button
            type="button"
            class="editor-body-grid__action"
            data-testid="editor-versions-entry"
            @click="emit('openVersions')"
          >{{ t('cd.versionManage') }}</button>
        </div>
        <div class="editor-body-grid__actions-right">
          <button
            type="button"
            class="editor-body-grid__action"
            data-testid="diff-toggle"
            :aria-pressed="activeDockPanel === 'diff'"
            @click="toggleDock('diff')"
          >{{ t('cd.diffToggle') }}</button>
          <button
            type="button"
            class="editor-body-grid__action"
            data-testid="sync-toggle"
            :aria-pressed="activeDockPanel === 'sync'"
            @click="toggleDock('sync')"
          >{{ t('cd.syncToggle') }}</button>
          <button
            type="button"
            class="editor-body-grid__action"
            data-testid="terminal-toggle"
            :aria-pressed="activeDockPanel === 'terminal'"
            @click="toggleDock('terminal')"
          >{{ t('cd.terminalToggle') }}</button>
        </div>
      </div>
      <div class="editor-body-grid__editor"><CodeEditorPane ref="editorPaneRef" :workspace-id="props.workspaceId" /></div>
    </div>
    <aside v-if="activeDockPanel" class="editor-body-grid__dock" data-testid="editor-dock" :aria-label="dockTitle">
      <header class="editor-body-grid__dock-header">
        <h2>{{ dockTitle }}</h2>
        <button
          v-if="activeDockPanel === 'terminal'"
          type="button"
          class="editor-body-grid__dock-close"
          data-testid="terminal-upload-entry"
          :title="t('cd.uploadTitle')"
          @click="openUploadPanel"
        >{{ t('cd.uploadToggle') }}</button>
        <button
          v-if="activeDockPanel === 'sync'"
          type="button"
          class="editor-body-grid__dock-close"
          data-testid="sync-versions-entry"
          @click="emit('openVersions')"
        >{{ t('cd.versionManage') }}</button>
        <button
          type="button"
          class="editor-body-grid__dock-close"
          data-testid="editor-dock-close"
          :aria-label="t('cd.closeDockAria', { title: dockTitle })"
          @click="closeDock"
        >{{ t('cd.close') }}</button>
      </header>
      <div class="editor-body-grid__dock-body">
        <DiffPanel v-if="activeDockPanel === 'diff'" :workspace-id="props.workspaceId" />
        <WorkspaceMaterialUpload v-if="activeDockPanel === 'upload'" :workspace-id="props.workspaceId" @uploaded="handleUploaded" />
        <WorkspaceSyncStatusPanel v-if="activeDockPanel === 'sync'" :workspace-id="props.workspaceId" @open-versions="emit('openVersions')" />
        <div v-if="hasOpenedTerminal" v-show="activeDockPanel === 'terminal'" class="editor-body-grid__terminal" data-testid="editor-terminal-panel" :aria-label="t('cd.terminalPanelAria')">
          <CodingTerminalPanel :workspace-id="props.workspaceId" />
        </div>
      </div>
    </aside>
  </section>
</template>

<style lang="scss" scoped>
.editor-body-grid { display: grid; min-width: 0; min-height: 0; height: 100%; grid-template-columns: minmax(15rem, 20rem) minmax(0, 1fr); gap: 0.75rem; }
.editor-body-grid.is-tree-collapsed { grid-template-columns: minmax(0, 1fr); }
.editor-body-grid.is-dock-open { grid-template-columns: minmax(15rem, 20rem) minmax(0, 1fr) clamp(24rem, 32vw, 34rem); }
.editor-body-grid.is-tree-collapsed.is-dock-open { grid-template-columns: minmax(0, 1fr) clamp(24rem, 32vw, 34rem); }
.editor-body-grid__tree, .editor-body-grid__editor { display: flex; min-width: 0; min-height: 0; }
.editor-body-grid__tree > *, .editor-body-grid__editor > * { width: 100%; }
.editor-body-grid__main { display: grid; min-width: 0; min-height: 0; grid-template-rows: auto minmax(0, 1fr); gap: 0.6rem; }
.editor-body-grid__actions { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem; }
.editor-body-grid__actions-left { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; }
.editor-body-grid__actions-right { display: flex; align-items: center; gap: 0.4rem; }
.editor-body-grid__action { padding: 0.3rem 0.75rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.7rem; font-weight: 800; }
.editor-body-grid__action:hover, .editor-body-grid__action[aria-pressed='true'] { border-color: var(--color-accent); background: var(--color-accent-soft); color: var(--color-accent); }
.editor-body-grid__dock { display: flex; min-width: 0; min-height: 0; flex-direction: column; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface-inset); overflow: hidden; }
.editor-body-grid__dock-header { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; min-height: 2.5rem; padding: 0 0.75rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface); }
.editor-body-grid__dock-header h2 { margin: 0 auto 0 0; color: var(--color-text-primary); font-size: 0.78rem; font-weight: 700; }
.editor-body-grid__dock-close { padding: 0.25rem 0.5rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.68rem; font-weight: 700; }
.editor-body-grid__dock-close:hover { background: var(--color-danger-soft); color: var(--color-danger); }
.editor-body-grid__dock-body { display: flex; min-height: 0; flex: 1; flex-direction: column; padding: 0.6rem; }
.editor-body-grid__dock-body > * { width: 100%; }
.editor-body-grid__terminal { display: flex; min-width: 0; min-height: 0; flex: 1; flex-direction: column; padding: 0.2rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.editor-body-grid__terminal > * { width: 100%; }
@media (max-width: 48rem) {
  .editor-body-grid, .editor-body-grid.is-dock-open, .editor-body-grid.is-tree-collapsed.is-dock-open { grid-template-columns: minmax(0, 1fr); grid-template-rows: auto minmax(20rem, 1fr) minmax(16rem, 0.6fr); overflow-y: auto; }
  .editor-body-grid__tree { min-height: 10rem; }
  .editor-body-grid__dock { min-height: 16rem; }
}
</style>

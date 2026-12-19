<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton } from 'element-plus'
import { useCodingStore } from '../stores/coding.store'
import { languageForPath } from '../editor-languages'
import CodeEditorHost from './CodeEditorHost.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props { workspaceId: string }
defineProps<Props>()
const store = useCodingStore()
const { activeFile, openTabFiles } = storeToRefs(store)

const statusText = computed(() => {
  if (activeFile.value?.saveStatus === 'saving') return t('cd.saveSaving')
  if (activeFile.value?.saveStatus === 'failed') return t('cd.saveFailed')
  if (activeFile.value?.saveStatus === 'unsaved') return t('cd.saveUnsaved')
  return t('cd.saveSaved')
})
const editorLanguage = computed(() => (activeFile.value ? languageForPath(activeFile.value.path) : 'plaintext'))

/**
 * 处理适配层回传的编辑内容，写入 store 草稿并标记未保存。
 * @param value 最新内容
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function updateContent(value: string) {
  if (!activeFile.value) return
  store.updateFileContent(activeFile.value.id, value)
}

/**
 * 判断事件目标是否位于 Monaco 编辑器内部（Monaco 的隐藏 textarea 属于编辑器上下文）。
 * @param target 事件目标
 * @return 是否在编辑器内
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function isInsideMonaco(target: EventTarget | null): boolean {
  return target instanceof HTMLElement && target.closest('.monaco-editor') !== null
}

/**
 * 判断事件目标是否为表单输入元素（Agent 输入框、终端或其他 input/textarea/contenteditable）。
 * @param target 事件目标
 * @return 是否为表单输入元素
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function isFormField(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) return false
  return target.closest('input, textarea, select, [contenteditable="true"]') !== null
}

/**
 * 监听 Ctrl/Cmd + S 保存当前文件（Monaco 未占用该快捷键，事件可冒泡到 window）。
 * 焦点位于 Agent 输入框、终端等表单控件时不触发，避免全局劫持输入中的保存快捷键。
 * @param event 键盘事件
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function handleSaveShortcut(event: KeyboardEvent) {
  if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 's') return
  if (!isInsideMonaco(event.target) && isFormField(event.target)) return
  event.preventDefault()
  void store.saveFile()
}

/**
 * 重试保存当前文件。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function retrySave() {
  void store.saveFile()
}

onMounted(() => window.addEventListener('keydown', handleSaveShortcut))
onBeforeUnmount(() => window.removeEventListener('keydown', handleSaveShortcut))

const editorHostRef = ref<InstanceType<typeof CodeEditorHost> | null>(null)

/**
 * 外部触发 Monaco 重新布局（抽屉全屏/打开动画完成后由父级调用）。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function relayout() {
  editorHostRef.value?.relayout()
}

defineExpose({ relayout })
</script>

<template>
  <section class="editor-pane panel-surface" :aria-label="t('cd.editorAria', { id: workspaceId })">
    <div v-if="openTabFiles.length" class="editor-tabs" role="tablist" :aria-label="t('cd.openFilesAria')">
      <span v-for="file in openTabFiles" :key="file.id" class="editor-tab" :class="{ 'is-active': activeFile?.id === file.id }" :data-tab-id="file.id" role="tab" :aria-selected="activeFile?.id === file.id" @click="store.selectFile(file.id)">
        <span class="editor-tab__name">{{ file.name }}</span>
        <span v-if="file.saveStatus === 'unsaved'" :class="'editor-tab__dirty'" :aria-label="t('cd.unsavedAria')">•</span>
        <button class="editor-tab__close" type="button" :aria-label="t('cd.closeFileAria', { name: file.name })" @click.stop="store.closeTab(file.id)">×</button>
      </span>
    </div>
    <div class="editor-heading">
      <div class="editor-heading__file"><span class="file-mark" aria-hidden="true">◇</span><strong id="editor-title">{{ activeFile?.name || t('cd.noFileSelected') }}</strong><span v-if="activeFile" class="editor-heading__path">{{ activeFile.path }}</span></div>
      <div class="editor-heading__meta"><span>{{ activeFile?.language || 'text' }}</span><span class="editor-status" :class="`is-${activeFile?.saveStatus || 'saved'}`" role="status">{{ statusText }}</span><ElButton v-if="activeFile?.saveStatus === 'failed'" data-retry-save link type="danger" @click="retrySave">{{ t('common.retry') }}</ElButton></div>
    </div>
    <div v-if="activeFile?.binary" class="editor-binary-banner" role="note">
      <strong>{{ t('cd.binaryTitle') }}</strong>
      <span>{{ t('cd.binaryDesc', { name: activeFile.name }) }}</span>
    </div>
    <div v-if="activeFile" class="editor-body">
      <CodeEditorHost ref="editorHostRef" :model-value="activeFile.content || ''" :language="editorLanguage" :read-only="Boolean(activeFile.binary)" @update:model-value="updateContent" />
    </div>
    <div v-else class="editor-empty"><strong>{{ t('cd.editorEmptyTitle') }}</strong><span>{{ t('cd.editorEmptyDesc') }}</span></div>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.editor-pane { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.editor-tabs { display: flex; align-items: center; gap: 0.25rem; padding: 0.35rem 0.55rem 0; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); overflow-x: auto; }
.editor-tab { display: inline-flex; align-items: center; gap: 0.35rem; min-height: 1.75rem; padding: 0.3rem 0.55rem; border: 1px solid transparent; border-bottom: 0; border-radius: var(--radius-sm) var(--radius-sm) 0 0; color: var(--color-text-muted); cursor: pointer; font-size: 0.7rem; white-space: nowrap; }
.editor-tab:hover:not(.is-active) { background: var(--color-fill-subtle); color: var(--color-text-primary); }
.editor-tab.is-active { border-color: var(--color-border); border-top: 2px solid var(--color-accent); background: var(--color-surface); color: var(--color-text-primary); font-weight: 700; }
.editor-tab__dirty { color: var(--color-warning); }
.editor-tab__close { display: inline-grid; place-items: center; width: 1.15rem; height: 1.15rem; padding: 0; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.78rem; line-height: 1; }
.editor-tab__close:hover { background: var(--color-danger-soft); color: var(--color-danger); }
.editor-heading { display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; min-height: 3.1rem; padding: 0 1rem; border-bottom: 1px solid var(--color-border); }
.editor-heading__file, .editor-heading__meta { display: flex; align-items: center; min-width: 0; gap: 0.55rem; }
.editor-heading__file strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.78rem; text-overflow: ellipsis; white-space: nowrap; }
.file-mark { color: var(--color-accent); }
.editor-heading__path, .editor-heading__meta { color: var(--color-text-muted); font-size: 0.65rem; }
.editor-heading__path { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.editor-status { padding: 0.2rem 0.4rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); }
.editor-status.is-unsaved, .editor-status.is-saving { background: var(--color-warning-soft); color: var(--color-warning); }
.editor-status.is-failed { background: var(--color-danger-soft); color: var(--color-danger); }
.editor-body { display: flex; min-height: 0; flex: 1; background: var(--color-code-bg-raised); }
.editor-body :deep(.code-editor-host) { flex: 1; }
.editor-binary-banner { display: grid; gap: 0.25rem; padding: 0.55rem 1rem; border-bottom: 1px solid var(--color-warning-line, var(--color-border)); background: var(--color-warning-soft); color: var(--color-warning); font-size: 0.68rem; }
.editor-binary-banner span { color: var(--color-text-muted); }
.editor-empty { display: grid; place-items: center; min-height: 20rem; gap: 0.4rem; color: var(--color-text-muted); font-size: 0.78rem; }
.editor-empty strong { color: var(--color-text-primary); }
@media (max-width: 40rem) { .editor-heading__path { display: none; } .editor-heading__meta > span:first-child { display: none; } }
</style>

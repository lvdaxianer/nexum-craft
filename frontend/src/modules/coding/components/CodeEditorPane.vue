<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton } from 'element-plus'
import { useCodingStore } from '../stores/coding.store'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()
const { activeFile } = storeToRefs(store)
const draft = ref('')

watch(() => activeFile.value?.id, () => { draft.value = activeFile.value?.content || '' }, { immediate: true })

const statusText = computed(() => {
  if (activeFile.value?.saveStatus === 'saving') return '保存中'
  if (activeFile.value?.saveStatus === 'failed') return '保存失败'
  if (activeFile.value?.saveStatus === 'unsaved') return '未保存'
  return '已保存'
})

/**
 * 将编辑器输入同步到工作区草稿。
 * @param event 编辑器输入事件
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function updateContent(event: Event) {
  if (!activeFile.value) return
  const target = event.target as HTMLTextAreaElement
  draft.value = target.value
  store.updateFileContent(activeFile.value.id, target.value)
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
</script>

<template>
  <section class="editor-pane panel-surface" :aria-label="`${props.workspaceId} 编辑器`">
    <div class="editor-heading">
      <div class="editor-heading__file"><span class="file-mark" aria-hidden="true">◇</span><strong id="editor-title">{{ activeFile?.name || '未选择文件' }}</strong><span v-if="activeFile" class="editor-heading__path">{{ activeFile.path }}</span></div>
      <div class="editor-heading__meta"><span>{{ activeFile?.language || 'text' }}</span><span class="editor-status" :class="`is-${activeFile?.saveStatus || 'saved'}`" role="status">{{ statusText }}</span><ElButton v-if="activeFile?.saveStatus === 'failed'" link type="danger" @click="retrySave">重试</ElButton></div>
    </div>
    <div v-if="activeFile" class="editor-body">
      <div class="line-numbers" aria-hidden="true"><span v-for="line in (draft.split('\n').length || 1)" :key="line">{{ line }}</span></div>
      <!-- 组件库无代码编辑器能力，保留原生 textarea 作为编辑载体 -->
      <textarea :value="draft" :aria-label="`编辑 ${activeFile.name}`" spellcheck="false" @input="updateContent"></textarea>
    </div>
    <div v-else class="editor-empty"><strong>选择一个文件开始编码</strong><span>从左侧文件树选择文件。</span></div>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.editor-pane { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.editor-heading { display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; min-height: 3.1rem; padding: 0 1rem; border-bottom: 1px solid var(--color-border); }
.editor-heading__file, .editor-heading__meta { display: flex; align-items: center; min-width: 0; gap: 0.55rem; }
.editor-heading__file strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.78rem; text-overflow: ellipsis; white-space: nowrap; }
.file-mark { color: var(--color-accent); }
.editor-heading__path, .editor-heading__meta { color: var(--color-text-muted); font-size: 0.65rem; }
.editor-heading__path { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.editor-status { padding: 0.2rem 0.4rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); }
.editor-status.is-unsaved, .editor-status.is-saving { background: var(--color-warning-soft); color: var(--color-warning); }
.editor-status.is-failed { background: var(--color-danger-soft); color: var(--color-danger); }
.editor-body { display: grid; min-height: 0; flex: 1; grid-template-columns: 2.7rem minmax(0, 1fr); background: var(--color-code-bg-raised); }
.line-numbers { display: grid; align-content: start; padding: 1rem 0.55rem 1rem 0; color: var(--color-code-muted); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.7rem; line-height: 1.65; text-align: right; user-select: none; }
.editor-body textarea { width: 100%; min-height: 15rem; padding: 1rem 1rem 1rem 0.4rem; border: 0; outline: 0; background: transparent; color: var(--color-code-text); font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.78rem; line-height: 1.65; resize: none; tab-size: 2; }
.editor-empty { display: grid; place-items: center; min-height: 20rem; gap: 0.4rem; color: var(--color-text-muted); font-size: 0.78rem; }
.editor-empty strong { color: var(--color-text-primary); }
@media (max-width: 40rem) { .editor-heading__path { display: none; } .editor-heading__meta > span:first-child { display: none; } }
</style>

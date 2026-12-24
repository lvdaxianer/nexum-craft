<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { storeToRefs } from 'pinia'
import { useProjectMaterialStore } from '../stores/project-material.store'
import { renderMarkdown } from '@/components/editor/markdown'
import { downloadProjectMaterialRequest } from '../api'

const route = useRoute()
const store = useProjectMaterialStore()
const { items, selected, loading, saving, error, saveError, keyword, includeDeprecated, page, total, totalPages } = storeToRefs(store)
const projectId = computed(() => String(route.params.id))
const title = ref('')
const content = ref('')
const groupName = ref('')
const tagsText = ref('')
const editorMode = ref<'split' | 'edit' | 'preview'>('split')
const status = ref<'idle' | 'dirty' | 'saving' | 'saved' | 'error'>('idle')
const showCreate = ref(false)
const downloading = ref(false)
const downloadError = ref('')
let saveTimer: number | undefined

const previewHtml = computed(() => renderMarkdown(content.value))
const tags = computed(() => tagsText.value.split(',').map((tag) => tag.trim()).filter(Boolean).filter((tag, index, all) => all.indexOf(tag) === index))
const activeMaterial = computed(() => selected.value)
const isEditableMaterial = computed(() => {
  const material = activeMaterial.value
  if (!material) return true
  const filename = material.originalFilename?.toLowerCase() ?? ''
  return !material.contentType || material.contentType.startsWith('text/') || material.contentType.includes('markdown')
    || filename.endsWith('.md') || filename.endsWith('.markdown') || filename.endsWith('.txt')
})

function hydrate(material = selected.value) {
  title.value = material?.title ?? ''
  content.value = material?.content ?? ''
  groupName.value = material?.groupName ?? ''
  tagsText.value = material?.tags.join(', ') ?? ''
  downloadError.value = ''
  status.value = material ? 'saved' : 'idle'
}

async function loadMaterials(nextPage = 1) {
  await store.load({ page: nextPage })
  if (!selected.value && items.value[0]) await store.open(items.value[0].id)
}

function selectMaterial(id: string) {
  void store.open(id).then(() => hydrate())
}

function newMaterial() {
  if (saving.value) return
  if (status.value === 'dirty' && !window.confirm('当前资料还有未保存修改，确定放弃并新建资料吗？')) return
  store.selected = null
  hydrate(null)
  showCreate.value = true
}

async function saveDraft() {
  if (!title.value.trim()) return
  status.value = 'saving'
  try {
    const input = { title: title.value.trim(), content: content.value, groupName: groupName.value.trim() || null, tags: tags.value, aiSearchable: true }
    if (activeMaterial.value) {
      await store.save(activeMaterial.value.id, { ...input, version: activeMaterial.value.version })
    } else {
      await store.create(input)
      showCreate.value = false
    }
    status.value = 'saved'
  } catch {
    status.value = 'error'
  }
}

function scheduleSave() {
  if (!activeMaterial.value && !showCreate.value) return
  status.value = 'dirty'
  if (saveTimer) window.clearTimeout(saveTimer)
  saveTimer = window.setTimeout(() => { void saveDraft() }, 850)
}

async function onUpload(event: Event) {
  if (saving.value) return
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  try {
    await store.upload(file, groupName.value, tags.value)
    await store.open(store.selected?.id ?? '')
    hydrate()
  } catch {
    status.value = 'error'
  } finally {
    input.value = ''
  }
}

async function toggleDeprecated() {
  await store.load({ page: 1, includeDeprecated: includeDeprecated.value })
}

async function downloadMaterial() {
  if (!activeMaterial.value || downloading.value) return
  downloading.value = true
  downloadError.value = ''
  try {
    const result = await downloadProjectMaterialRequest(projectId.value, activeMaterial.value.id)
    const url = URL.createObjectURL(result.blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = result.filename
    anchor.click()
    URL.revokeObjectURL(url)
  } catch {
    downloadError.value = '下载失败，请重试。'
  } finally {
    downloading.value = false
  }
}

async function changeLifecycle() {
  if (!activeMaterial.value || saving.value) return
  try {
    if (activeMaterial.value.status === 'ACTIVE') await store.deprecate(activeMaterial.value)
    else await store.restore(activeMaterial.value)
    await store.open(activeMaterial.value.id)
    hydrate()
  } catch {
    status.value = 'error'
  }
}

watch([title, content, groupName, tagsText], scheduleSave)
watch(selected, () => hydrate())
onMounted(() => {
  store.reset(projectId.value)
  void loadMaterials()
})
</script>

<template>
  <div class="material-library">
    <header class="library-header">
      <div>
        <RouterLink class="back-link" :to="`/projects/${projectId}`">← 返回项目</RouterLink>
        <p class="eyebrow">PROJECT / KNOWLEDGE BASE</p>
        <h1>项目资料库</h1>
        <p class="subhead">与项目共享的资料，可在线编辑，也可以作为 AI 上下文检索。</p>
      </div>
      <div class="header-actions">
        <div class="upload-control"><label class="upload-button" :class="{ disabled: saving }" title="支持任意资料，文本可在线编辑，附件最大 10MB">上传资料<input type="file" :disabled="saving" hidden @change="onUpload"></label><small>文本可在线编辑 · 附件最大 10MB</small></div>
        <button class="primary-button" type="button" :disabled="saving" @click="newMaterial">新建资料 ＋</button>
      </div>
    </header>

    <div class="library-toolbar">
      <input v-model="keyword" aria-label="搜索资料" placeholder="搜索标题、正文、标签…" @input="loadMaterials(1)">
      <label class="filter-check"><input v-model="includeDeprecated" type="checkbox" @change="toggleDeprecated"> 显示已废弃</label>
      <span class="count-label">共 {{ total }} 份资料</span>
    </div>

    <div class="library-layout">
      <aside class="material-list" aria-label="项目资料列表">
        <div v-if="loading && !items.length" class="list-state">正在加载资料…</div>
        <div v-else-if="error" class="list-state list-state--error">{{ error }}<button type="button" @click="loadMaterials(page)">重试</button></div>
        <div v-else-if="!items.length" class="list-state">还没有资料，先新建一篇项目说明吧。</div>
        <button v-for="material in items" :key="material.id" class="material-row" :class="{ 'material-row--active': selected?.id === material.id }" type="button" @click="selectMaterial(material.id)">
          <span class="material-row__title">{{ material.title }}</span>
          <span class="material-row__meta">{{ material.groupName || '未分组' }} · v{{ material.currentVersion }}</span>
          <span class="tag-line"><em v-for="tag in material.tags" :key="tag">#{{ tag }}</em><small v-if="material.status === 'DEPRECATED'">已废弃</small></span>
        </button>
        <div v-if="totalPages > 1" class="pager"><button type="button" :disabled="page <= 1" @click="loadMaterials(page - 1)">上一页</button><span>{{ page }} / {{ totalPages }}</span><button type="button" :disabled="page >= totalPages" @click="loadMaterials(page + 1)">下一页</button></div>
      </aside>

      <main class="material-editor" aria-label="资料编辑器">
        <div v-if="activeMaterial || showCreate" class="editor-shell">
          <div class="editor-header">
            <input v-model="title" class="title-input" aria-label="资料标题" placeholder="资料标题" maxlength="160">
            <div class="editor-actions">
              <span class="save-state" :class="`save-state--${status}`">{{ status === 'saving' ? '保存中…' : status === 'dirty' ? '有未保存修改' : status === 'error' ? '保存失败，可重试' : '已保存' }}</span>
              <button v-if="activeMaterial" class="ghost-button" type="button" :disabled="saving" @click="changeLifecycle">{{ activeMaterial.status === 'ACTIVE' ? '废弃资料' : '恢复资料' }}</button>
              <button v-if="activeMaterial?.downloadable" class="ghost-button" type="button" :disabled="downloading" @click="downloadMaterial">{{ downloading ? '下载中…' : '下载原文件' }}</button>
              <button class="primary-button" type="button" :disabled="saving || !title.trim()" @click="saveDraft">{{ saving ? '保存中…' : '立即保存' }}</button>
            </div>
          </div>
          <div class="metadata-row">
            <input v-model="groupName" aria-label="资料分组" placeholder="分组（可选）" maxlength="128">
            <input v-model="tagsText" aria-label="资料标签" placeholder="标签，用逗号分隔">
            <span class="hint">不绑定 Git 分支 · 状态只有正常 / 已废弃</span>
          </div>
          <p v-if="saveError" class="save-error">{{ saveError }} <button type="button" @click="saveDraft">重试</button></p>
          <p v-if="downloadError" class="save-error">{{ downloadError }} <button type="button" @click="downloadMaterial">重试</button></p>
          <div v-if="isEditableMaterial" class="editor-modebar" role="tablist" aria-label="编辑预览模式">
            <button v-for="mode in (['split', 'edit', 'preview'] as const)" :key="mode" type="button" :class="{ active: editorMode === mode }" @click="editorMode = mode">{{ mode === 'split' ? '编辑 + 预览' : mode === 'edit' ? '仅编辑' : '仅预览' }}</button>
          </div>
          <div v-if="isEditableMaterial" class="editor-panes" :class="`editor-panes--${editorMode}`">
            <textarea v-if="editorMode !== 'preview'" v-model="content" aria-label="Markdown 正文" placeholder="用 Markdown 编写项目资料…"></textarea>
            <div v-if="editorMode !== 'edit'" class="preview-pane"><div v-if="content.trim()" class="markdown-body" v-html="previewHtml"></div><span v-else class="empty-preview">预览会随着编辑实时更新。</span></div>
          </div>
          <div v-else class="attachment-pane"><strong>{{ activeMaterial?.originalFilename || activeMaterial?.title }}</strong><span>该资料为附件格式，支持下载；在线编辑仅对 Markdown/TXT 等文本资料开放。</span><button class="primary-button" type="button" :disabled="downloading" @click="downloadMaterial">{{ downloading ? '下载中…' : '下载资料' }}</button></div>
        </div>
        <div v-else class="editor-empty"><strong>选择一份资料开始编辑</strong><span>资料属于当前项目，不需要绑定某个工作区或 Git 分支。</span><button class="primary-button" type="button" @click="newMaterial">新建第一份资料</button></div>
      </main>
    </div>
  </div>
</template>

<style scoped>
.material-library { display: grid; gap: 1rem; }
.library-header, .library-toolbar, .material-list, .material-editor { border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.library-header { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding: 1.4rem 1.6rem; background: linear-gradient(135deg, var(--color-accent-soft), var(--color-surface) 55%); }
.back-link { color: var(--color-text-muted); font-size: .75rem; text-decoration: none; }
.eyebrow { margin: .7rem 0 0; color: var(--color-accent); font-size: .64rem; font-weight: 800; letter-spacing: .14em; }
h1 { margin: .35rem 0 0; color: var(--color-text-primary); font-size: clamp(1.6rem, 3vw, 2.2rem); letter-spacing: -.07em; }
.subhead { margin: .5rem 0 0; color: var(--color-text-secondary); font-size: .8rem; }
.header-actions, .editor-actions { display: flex; align-items: center; gap: .55rem; flex-wrap: wrap; }
.upload-control { display: grid; gap: .2rem; justify-items: start; }.upload-control small { color: var(--color-text-muted); font-size: .62rem; }
.primary-button, .upload-button, .ghost-button { min-height: 2.25rem; padding: .55rem .8rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-md); background: var(--color-accent-soft); color: var(--color-accent); font-size: .74rem; font-weight: 800; cursor: pointer; }
.primary-button:disabled, .ghost-button:disabled, .upload-button.disabled { cursor: not-allowed; opacity: .55; }
.upload-button { display: inline-flex; align-items: center; }
.ghost-button { border-color: var(--color-border); background: transparent; color: var(--color-text-secondary); }
.library-toolbar { display: flex; align-items: center; gap: .8rem; padding: .65rem .8rem; }
.library-toolbar input[type='text'], .library-toolbar input:not([type]), .metadata-row input { min-width: 0; flex: 1; padding: .6rem .7rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface-inset); color: var(--color-text-primary); font-size: .78rem; }
.filter-check, .count-label, .hint { color: var(--color-text-muted); font-size: .72rem; white-space: nowrap; }
.library-layout { display: grid; grid-template-columns: minmax(15rem, 25%) minmax(0, 1fr); gap: 1rem; min-height: 32rem; }
.material-list { display: flex; flex-direction: column; overflow: hidden; }
.material-row { display: grid; gap: .22rem; padding: .85rem .95rem; border: 0; border-bottom: 1px solid var(--color-border); background: transparent; color: inherit; text-align: left; cursor: pointer; }
.material-row:hover, .material-row--active { background: var(--color-accent-soft); }
.material-row__title { overflow: hidden; color: var(--color-text-primary); font-size: .8rem; font-weight: 800; text-overflow: ellipsis; white-space: nowrap; }
.material-row__meta, .tag-line { color: var(--color-text-muted); font-size: .66rem; }
.tag-line { display: flex; gap: .35rem; flex-wrap: wrap; }.tag-line em { color: var(--color-accent); font-style: normal; }.tag-line small { color: #b45309; }
.list-state, .editor-empty { display: grid; place-items: center; gap: .7rem; min-height: 15rem; padding: 1.5rem; color: var(--color-text-muted); font-size: .78rem; text-align: center; }.list-state--error, .save-error { color: #b42318; }
.list-state button, .save-error button { border: 0; background: transparent; color: var(--color-accent); cursor: pointer; text-decoration: underline; }
.pager { display: flex; align-items: center; justify-content: space-between; gap: .5rem; margin-top: auto; padding: .65rem .8rem; color: var(--color-text-muted); font-size: .68rem; }.pager button { border: 0; background: transparent; color: var(--color-accent); cursor: pointer; }.pager button:disabled { color: var(--color-text-muted); cursor: not-allowed; }
.material-editor { min-width: 0; overflow: hidden; }.editor-shell { display: grid; gap: .65rem; padding: 1rem; }.editor-header { display: flex; align-items: center; justify-content: space-between; gap: 1rem; }.title-input { min-width: 0; flex: 1; border: 0; outline: 0; background: transparent; color: var(--color-text-primary); font-size: 1.2rem; font-weight: 800; }.save-state { color: var(--color-text-muted); font-size: .68rem; }.save-state--dirty { color: #b45309; }.save-state--error { color: #b42318; }.save-state--saved { color: var(--color-accent); }
.metadata-row { display: flex; align-items: center; gap: .5rem; }.metadata-row input { flex: 0 1 14rem; }.hint { margin-left: auto; }.save-error { margin: 0; font-size: .72rem; }.editor-modebar { display: flex; gap: .25rem; border-bottom: 1px solid var(--color-border); }.editor-modebar button { padding: .5rem .7rem; border: 0; border-bottom: 2px solid transparent; background: transparent; color: var(--color-text-muted); font-size: .72rem; cursor: pointer; }.editor-modebar button.active { border-bottom-color: var(--color-accent); color: var(--color-accent); font-weight: 800; }
.editor-panes { display: grid; grid-template-columns: 1fr 1fr; min-height: 27rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); overflow: hidden; }.editor-panes--edit, .editor-panes--preview { grid-template-columns: 1fr; }.editor-panes textarea { width: 100%; min-height: 27rem; padding: 1rem; border: 0; border-right: 1px solid var(--color-border); outline: 0; resize: vertical; background: var(--color-surface-inset); color: var(--color-text-primary); font: .78rem/1.7 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; }.preview-pane { min-width: 0; padding: 1rem 1.15rem; overflow: auto; color: var(--color-text-secondary); font-size: .8rem; line-height: 1.7; }.empty-preview { color: var(--color-text-muted); }.markdown-body :deep(h1), .markdown-body :deep(h2), .markdown-body :deep(h3) { color: var(--color-text-primary); }.markdown-body :deep(blockquote) { padding-left: .7rem; border-left: 3px solid var(--color-accent-line); }.markdown-body :deep(code) { padding: .1rem .25rem; background: var(--color-fill); }.markdown-body :deep(pre) { padding: .7rem; background: var(--color-code-bg); }
.attachment-pane { display: grid; justify-items: start; gap: .75rem; min-height: 18rem; padding: 2rem; border: 1px dashed var(--color-border); border-radius: var(--radius-md); color: var(--color-text-secondary); font-size: .78rem; }
@media (max-width: 800px) { .library-header, .editor-header, .metadata-row { align-items: stretch; flex-direction: column; }.library-layout { grid-template-columns: 1fr; }.material-list { max-height: 22rem; }.hint { margin-left: 0; }.editor-panes { grid-template-columns: 1fr; }.editor-panes textarea { border-right: 0; border-bottom: 1px solid var(--color-border); } }
</style>

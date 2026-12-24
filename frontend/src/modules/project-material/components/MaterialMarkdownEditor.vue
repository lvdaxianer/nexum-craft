<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElButton, ElCheckbox, ElInput, ElRadioButton, ElRadioGroup } from 'element-plus'
import { ApiError } from '@/api'
import { useI18n } from '@/i18n'
import { applyMarkdownAction, renderMarkdown, type MarkdownAction } from '@/components/editor/markdown'
import { useProjectMaterialStore } from '../stores/project-material.store'

const props = defineProps<{ materialId: string }>()
const emit = defineEmits<{ discardClose: []; created: [materialId: string] }>()
const { t } = useI18n()
const store = useProjectMaterialStore()
const isDraftSession = props.materialId === 'new'
const createdId = ref<string | null>(null)

const title = ref('')
const content = ref('')
const autoTitle = ref('')
const titleEditedManually = ref(false)
const groupName = ref('')
const tagsText = ref('')
const aiSearchable = ref(true)
const mode = ref<'split' | 'edit' | 'preview'>('split')
const saveState = ref<'saved' | 'dirty' | 'saving' | 'error'>('saved')
const saveErrorMsg = ref('')
const isHydrating = ref(true)
const detailReady = ref(false)
const scrollTop = ref(0)
const textareaRef = ref<HTMLTextAreaElement>()
const baseVersion = ref(0)
let changeRevision = 0
let savedRevision = 0
let saveTimer: number | undefined
let inFlightSave: Promise<boolean> | null = null

const previewHtml = computed(() => renderMarkdown(content.value))
const lineNumbers = computed(() => Array.from({ length: content.value.split('\n').length }, (_, index) => index + 1))
const parsedTags = computed(() => tagsText.value.split(/[,，]/).map((tag) => tag.trim()).filter(Boolean).slice(0, 16))
const statusText = computed(() => ({ saved: t('mat.statusSaved'), dirty: t('mat.statusDirty'), saving: t('mat.statusSaving'), error: t('mat.statusError') })[saveState.value])
const charCount = computed(() => content.value.length)
const lineCount = computed(() => lineNumbers.value.length)

watch([title, content, groupName, tagsText, aiSearchable], () => {
  if (isHydrating.value || !detailReady.value) return
  changeRevision += 1
  saveErrorMsg.value = ''
  saveState.value = 'dirty'
  scheduleSave()
})

function hydrateInitial(detail: { title: string; content: string; groupName: string | null; tags: string[]; aiSearchable: boolean; version: number }) {
  isHydrating.value = true
  title.value = detail.title
  autoTitle.value = ''
  titleEditedManually.value = Boolean(detail.title.trim())
  content.value = detail.content
  groupName.value = detail.groupName ?? ''
  tagsText.value = detail.tags.join(', ')
  aiSearchable.value = detail.aiSearchable
  baseVersion.value = detail.version
  changeRevision = 0
  savedRevision = 0
  saveState.value = 'saved'
  detailReady.value = true
  void nextTick(() => { isHydrating.value = false })
}

if (isDraftSession) {
  detailReady.value = true
  void nextTick(() => { isHydrating.value = false })
}

watch(() => store.details[props.materialId], (detail) => {
  if (detail && !detailReady.value) hydrateInitial(detail)
}, { immediate: true })

function onContentInput(event: Event) {
  const nextContent = (event.target as HTMLTextAreaElement).value
  content.value = nextContent
  syncTitleFromContent(nextContent)
}

function deriveTitleFromMarkdown(markdown: string): string {
  let inFence = false
  for (const line of markdown.split(/\r?\n/)) {
    const trimmed = line.trim()
    if (trimmed.startsWith('```')) {
      inFence = !inFence
      continue
    }
    if (inFence) continue
    const match = line.match(/^\s{0,3}#{1,6}\s+(.+?)\s*#*\s*$/)
    if (match) return match[1].trim().slice(0, 160)
  }
  return ''
}

function syncTitleFromContent(markdown: string) {
  if (titleEditedManually.value) return
  const derived = deriveTitleFromMarkdown(markdown)
  if (!derived || (title.value.trim() && title.value !== autoTitle.value)) return
  autoTitle.value = derived
  title.value = derived
}

function onTitleInput() {
  if (title.value.trim() !== autoTitle.value) titleEditedManually.value = true
}

onMounted(() => {
  window.addEventListener('beforeunload', onBeforeUnload)
  window.addEventListener('keydown', onWindowKeydown)
  if (!isDraftSession && !store.details[props.materialId]) void store.open(props.materialId)
})

function scheduleSave() {
  clearTimeout(saveTimer)
  saveTimer = window.setTimeout(() => { void flushSave('auto') }, 900)
}

function saveErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.code === 'PROJECT_MATERIAL_VERSION_CONFLICT') return t('mat.versionConflict')
  if (error instanceof ApiError && error.code === 'PROJECT_MATERIAL_TITLE_CONFLICT') return t('mat.titleConflict')
  return error instanceof Error && error.message ? `${t('mat.saveErrorBanner')} ${error.message}` : t('mat.saveErrorBanner')
}

function flushSave(mode: 'auto' | 'manual' | 'close' = 'auto'): Promise<boolean> {
  if (!detailReady.value || !props.materialId) return Promise.resolve(true)
  if (saveState.value === 'saved' && changeRevision === savedRevision && !inFlightSave) return Promise.resolve(true)
  if (inFlightSave) {
    return inFlightSave.then(() => {
      if (saveState.value === 'error') return false
      return changeRevision !== savedRevision ? flushSave(mode) : true
    })
  }
  const currentTitle = title.value.trim()
  const derivedTitle = !titleEditedManually.value ? deriveTitleFromMarkdown(content.value) : ''
  const resolvedTitle = currentTitle || derivedTitle
  if (!currentTitle && resolvedTitle) {
    autoTitle.value = resolvedTitle
    title.value = resolvedTitle
  }
  if (!resolvedTitle) {
    if (mode === 'auto') { saveState.value = 'dirty'; return Promise.resolve(false) }
    saveState.value = 'error'
    saveErrorMsg.value = mode === 'close' ? t('mat.closeNeedsTitle') : t('mat.titleRequired')
    return Promise.resolve(false)
  }

  clearTimeout(saveTimer)
  const revisionAtStart = changeRevision
  const basePayload = { title: resolvedTitle, content: content.value, groupName: groupName.value.trim() || null, tags: parsedTags.value, aiSearchable: aiSearchable.value }
  const targetId = createdId.value || (isDraftSession ? null : props.materialId)
  saveState.value = 'saving'
  saveErrorMsg.value = ''

  const task = (async () => {
    try {
      if (!targetId) {
        const saved = await store.create(basePayload)
        createdId.value = saved.id
        baseVersion.value = saved.version
        emit('created', saved.id)
      } else {
        const saved = await store.save(targetId, { ...basePayload, version: baseVersion.value })
        baseVersion.value = saved.version
      }
      savedRevision = revisionAtStart
      if (changeRevision !== revisionAtStart) {
        saveState.value = 'dirty'
        scheduleSave()
      } else {
        saveState.value = 'saved'
      }
      return true
    } catch (error) {
      saveState.value = 'error'
      saveErrorMsg.value = saveErrorMessage(error)
      return false
    } finally {
      inFlightSave = null
    }
  })()
  inFlightSave = task
  return task
}

function runFormat(action: MarkdownAction) {
  if (mode.value === 'preview' || !textareaRef.value) return
  const textarea = textareaRef.value
  const result = applyMarkdownAction(content.value, textarea.selectionStart, textarea.selectionEnd, action)
  content.value = result.text
  void nextTick(() => {
    textarea.focus()
    textarea.setSelectionRange(result.selectionStart, result.selectionEnd)
  })
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Tab') {
    event.preventDefault()
    const textarea = textareaRef.value
    if (!textarea) return
    const start = textarea.selectionStart
    const next = `${content.value.slice(0, start)}  ${content.value.slice(textarea.selectionEnd)}`
    content.value = next
    void nextTick(() => { textarea.focus(); textarea.setSelectionRange(start + 2, start + 2) })
  }
}

function onWindowKeydown(event: KeyboardEvent) {
  if (!(event.metaKey || event.ctrlKey) || event.altKey) return
  const key = event.key.toLowerCase()
  if (key === 's') {
    event.preventDefault()
    void flushSave('manual')
  } else if (key === 'b') {
    event.preventDefault()
    runFormat('bold')
  } else if (key === 'i') {
    event.preventDefault()
    runFormat('italic')
  }
}

function onBeforeUnload(event: BeforeUnloadEvent) {
  if (saveState.value === 'dirty' || saveState.value === 'saving') {
    event.preventDefault()
    event.returnValue = ''
  }
}

onBeforeUnmount(() => {
  clearTimeout(saveTimer)
  window.removeEventListener('beforeunload', onBeforeUnload)
  window.removeEventListener('keydown', onWindowKeydown)
})

function handleManualSave() { void flushSave('manual') }

async function flushForClose(): Promise<boolean> {
  clearTimeout(saveTimer)
  if (isDraftSession && !createdId.value && changeRevision !== savedRevision && !title.value.trim() && !deriveTitleFromMarkdown(content.value)) {
    saveState.value = 'error'
    saveErrorMsg.value = t('mat.closeNeedsTitle')
    return false
  }
  if (saveState.value === 'error' && changeRevision === savedRevision) return false
  return flushSave('close')
}

defineExpose({ flushForClose })
</script>

<template>
  <div class="md-editor-workspace" :data-material-id="props.materialId">
    <div v-if="!detailReady" class="md-editor-loading" role="status">{{ store.loadingDetail ? t('mat.previewLoading') : (store.detailError || t('mat.previewLoading')) }}</div>
    <template v-else>
      <div class="md-meta-bar">
        <label class="meta-field meta-field--title"><span>{{ t('mat.fieldTitle') }}</span><ElInput v-model="title" :placeholder="t('mat.draftTitlePh')" :aria-label="t('mat.fieldTitle')" maxlength="160" @input="onTitleInput" /></label>
        <label class="meta-field meta-field--group"><span>{{ t('mat.colGroup') }}</span><ElInput v-model="groupName" :placeholder="t('mat.groupPh')" :aria-label="t('mat.colGroup')" maxlength="128" /></label>
        <label class="meta-field meta-field--tags"><span>{{ t('mat.colTags') }}</span><ElInput v-model="tagsText" :placeholder="t('mat.fieldTagsPh')" :aria-label="t('mat.colTags')" /></label>
        <ElCheckbox v-model="aiSearchable">{{ t('mat.aiSearchable') }}</ElCheckbox>
      </div>

      <div class="md-toolbar" role="toolbar" :aria-label="t('mat.toolbarAria')">
        <ElRadioGroup v-model="mode" size="small">
          <ElRadioButton value="edit">{{ t('mat.modeEdit') }}</ElRadioButton>
          <ElRadioButton value="split">{{ t('mat.modeSplit') }}</ElRadioButton>
          <ElRadioButton value="preview">{{ t('mat.modePreview') }}</ElRadioButton>
        </ElRadioGroup>
        <span class="toolbar-divider" aria-hidden="true"></span>
        <div class="format-actions">
          <ElButton size="small" text :disabled="mode === 'preview'" title="H2" @mousedown.prevent @click="runFormat('heading')">H2</ElButton>
          <ElButton size="small" text :disabled="mode === 'preview'" title="B" @mousedown.prevent @click="runFormat('bold')"><strong>B</strong></ElButton>
          <ElButton size="small" text :disabled="mode === 'preview'" title="I" @mousedown.prevent @click="runFormat('italic')"><em>I</em></ElButton>
          <ElButton size="small" text :disabled="mode === 'preview'" :title="t('mat.mdList')" @mousedown.prevent @click="runFormat('ul')">{{ t('mat.mdList') }}</ElButton>
          <ElButton size="small" text :disabled="mode === 'preview'" :title="t('mat.mdQuote')" @mousedown.prevent @click="runFormat('quote')">{{ t('mat.mdQuote') }}</ElButton>
          <ElButton size="small" text :disabled="mode === 'preview'" :title="t('mat.mdCode')" @mousedown.prevent @click="runFormat('code')">&lt;/&gt;</ElButton>
          <ElButton size="small" text :disabled="mode === 'preview'" :title="t('mat.mdLink')" @mousedown.prevent @click="runFormat('link')">{{ t('mat.mdLink') }}</ElButton>
        </div>
        <div class="save-actions">
          <span class="save-hint">{{ isDraftSession && !createdId ? t('mat.draftAutosaveHint') : t('mat.autosaveHint') }}</span>
          <span class="save-status" :class="`is-${saveState}`" role="status" aria-live="polite"><i class="status-dot" aria-hidden="true"></i>{{ statusText }}</span>
          <ElButton type="primary" size="small" data-testid="save-material-button" :loading="saveState === 'saving'" :disabled="saveState === 'saving' || saveState === 'saved'" @click="handleManualSave">{{ saveState === 'saving' ? t('mat.statusSaving') : t('mat.saveNow') }}</ElButton>
        </div>
      </div>

      <div v-if="saveState === 'error'" id="md-save-error-banner" class="md-save-error" role="alert">
        <span>{{ saveErrorMsg }}</span>
        <div class="error-actions">
          <ElButton size="small" text type="danger" data-testid="discard-draft-button" @click="emit('discardClose')">{{ t('mat.discardClose') }}</ElButton>
          <ElButton size="small" data-testid="retry-save-button" @click="handleManualSave">{{ t('mat.retrySave') }}</ElButton>
        </div>
      </div>

      <div class="md-editor-panes" :class="`is-${mode}`">
        <section v-if="mode !== 'preview'" class="editor-pane">
          <div class="pane-caption"><span>{{ t('mat.editorSource') }}</span><span class="mono">UTF-8</span></div>
          <div class="code-area">
            <div class="line-gutter" aria-hidden="true"><div class="line-gutter__inner" :style="{ transform: `translateY(${-scrollTop}px)` }"><span v-for="n in lineNumbers" :key="n">{{ n }}</span></div></div>
            <textarea ref="textareaRef" :value="content" :aria-label="t('mat.editorAria')" class="code-textarea" spellcheck="false" @input="onContentInput" @scroll="scrollTop = ($event.target as HTMLTextAreaElement).scrollTop" @keydown="onKeydown"></textarea>
          </div>
        </section>
        <section v-if="mode !== 'edit'" class="editor-pane preview-pane-wrap">
          <div class="pane-caption"><span>{{ t('mat.editorPreview') }}</span><span class="mono caption-sub">Markdown</span></div>
          <div class="preview-pane markdown-body" v-html="previewHtml"></div>
        </section>
      </div>

      <div class="md-editor-statusbar">
        <span class="mono">{{ charCount }} {{ t('mat.charUnit') }} · {{ lineCount }} {{ t('mat.lineUnit') }}</span>
        <span>{{ t('mat.editorShortcuts') }}</span>
      </div>
    </template>
  </div>
</template>

<style lang="scss" scoped>
.md-editor-workspace { flex: 1; min-height: 0; display: flex; flex-direction: column; }
.md-editor-loading { flex: 1; display: grid; place-items: center; color: var(--color-text-muted); font-size: var(--font-size-sm); }
.md-meta-bar { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem 0.75rem; padding: 0.5rem 1rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface); flex-shrink: 0; }
.meta-field { display: flex; align-items: center; gap: 0.4rem; min-width: 0; font-size: var(--font-size-xs); color: var(--color-text-secondary); }
.meta-field > span { flex-shrink: 0; white-space: nowrap; }.md-meta-bar :deep(.el-checkbox) { flex-shrink: 0; white-space: nowrap; }
.meta-field--title { flex: 0 1 16rem; }.meta-field--group { flex: 0 1 10rem; }.meta-field--tags { flex: 1 1 14rem; }
.md-toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; padding: 0.4rem 1rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface); flex-shrink: 0; }
.toolbar-divider { width: 1px; height: 1.1rem; background: var(--color-border); margin: 0 0.15rem; }
.format-actions, .save-actions { display: flex; align-items: center; flex-wrap: wrap; gap: 0.15rem; }
.format-actions :deep(.el-button) { min-height: 1.75rem; margin-left: 0; padding: 0 0.4rem; font-size: var(--font-size-sm); font-weight: 600; }
.save-actions { margin-left: auto; gap: 0.5rem; }
.save-hint { color: var(--color-text-muted); font-size: var(--font-size-xs); }
.save-status { display: inline-flex; align-items: center; gap: 0.35rem; font-size: var(--font-size-xs); white-space: nowrap; }
.save-status.is-saved { color: var(--color-accent-strong); }.save-status.is-dirty { color: var(--color-warning-ink); }.save-status.is-error { color: var(--color-danger-ink); }.save-status.is-saving { color: var(--color-text-muted); }
.status-dot { width: 0.4rem; height: 0.4rem; border-radius: 50%; background: currentColor; display: inline-block; }.caption-sub { color: var(--color-text-muted); font-weight: 400; }
.md-save-error { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem; padding: 0.45rem 1rem; background: var(--color-danger-soft); border-bottom: 1px solid var(--color-danger); color: var(--color-danger-ink); font-size: var(--font-size-sm); flex-shrink: 0; }
.error-actions { display: flex; align-items: center; gap: 0.35rem; }
.md-editor-panes { flex: 1; min-height: 0; display: grid; grid-template-columns: minmax(0, 1fr); }
.md-editor-panes.is-split { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); }
.editor-pane { min-width: 0; min-height: 0; display: flex; flex-direction: column; border-right: 1px solid var(--color-border); }
.editor-pane:last-child { border-right: 0; }
.pane-caption { height: 1.85rem; flex-shrink: 0; padding: 0 0.85rem; display: flex; align-items: center; justify-content: space-between; background: var(--color-surface-inset); border-bottom: 1px solid var(--color-border); color: var(--color-text-muted); font-size: var(--font-size-xs); font-weight: 600; letter-spacing: 0.04em; }
.code-area { flex: 1; min-height: 0; display: flex; background: var(--color-surface-inset); }
.line-gutter { width: 2.75rem; flex-shrink: 0; overflow: hidden; padding: 0.85rem 0.5rem 0.85rem 0; border-right: 1px solid var(--color-border); background: var(--color-surface-raised); color: var(--color-text-muted); font: var(--font-size-base)/1.75 var(--font-mono); text-align: right; user-select: none; }
.line-gutter__inner { display: grid; }
.code-textarea { flex: 1; min-width: 0; border: 0; outline: 0; resize: none; padding: 0.85rem 1rem; background: var(--color-surface-inset); color: var(--color-text-primary); font: var(--font-size-base)/1.75 var(--font-mono); }
.preview-pane { flex: 1; min-height: 0; overflow-y: auto; padding: 0.85rem 1.4rem 1.5rem; color: var(--color-text-secondary); font-size: var(--font-size-base); line-height: 1.75; }
.preview-pane :deep(h1), .preview-pane :deep(h2), .preview-pane :deep(h3) { color: var(--color-text-primary); margin: 0.8rem 0 0.45rem; line-height: 1.4; }.preview-pane :deep(h1) { font-size: var(--font-size-doc-h1); }.preview-pane :deep(h2) { font-size: var(--font-size-doc-h2); }.preview-pane :deep(p) { margin: 0.4rem 0; }
.preview-pane :deep(blockquote) { margin: 0.7rem 0; padding: 0.45rem 0.75rem; border-left: 3px solid var(--color-accent); background: var(--color-accent-soft); }.preview-pane :deep(pre) { padding: 0.75rem; overflow-x: auto; border-radius: var(--radius-sm); background: var(--color-code-bg); color: var(--color-code-text); }.preview-pane :deep(table) { width: 100%; border-collapse: collapse; margin: 0.65rem 0; font-size: var(--font-size-sm); }.preview-pane :deep(th), .preview-pane :deep(td) { border: 1px solid var(--color-border); padding: 0.35rem 0.55rem; text-align: left; }.preview-pane :deep(th) { background: var(--color-surface-inset); color: var(--color-text-primary); font-weight: 600; }.preview-pane :deep(code) { font-family: var(--font-mono); font-size: var(--font-size-xs); }.preview-pane :deep(p code), .preview-pane :deep(li code) { padding: 0.1rem 0.3rem; border-radius: 3px; background: var(--color-surface-raised); color: var(--color-text-primary); }
.md-editor-statusbar { min-height: 2rem; display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 0.5rem; padding: 0.25rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: var(--font-size-xs); }
.mono { font-family: var(--font-mono); font-variant-numeric: tabular-nums; }
@media (max-width: 900px) { .md-editor-panes.is-split { grid-template-columns: minmax(0, 1fr); grid-template-rows: minmax(16rem, 1fr) minmax(16rem, 1fr); overflow-y: auto; }.save-hint { display: none; } }
</style>

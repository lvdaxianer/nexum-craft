<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { ElButton, ElInput, ElRadioButton, ElRadioGroup } from 'element-plus'
import { Download, RefreshRight, Search, ZoomIn, ZoomOut } from '@element-plus/icons-vue'
import pdfWorkerUrl from 'pdfjs-dist/build/pdf.worker.min.mjs?url'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useI18n } from '@/i18n'
import { downloadProjectMaterialRequest, saveBlobAsFile } from '../api'
import { formatFileSize, getMaterialKind } from '../utils/material-kind'
import { parseWordPreviewHtml, parseWorkbookPreview, PREVIEW_MAX_COLS, PREVIEW_MAX_ROWS, type WorkbookPreviewData } from '../utils/material-preview'
import { useProjectMaterialStore } from '../stores/project-material.store'

type PdfDocumentLike = {
  numPages: number
  getPage: (page: number) => Promise<{ getViewport: (options: { scale: number }) => { width: number; height: number }; render: (options: { canvasContext: CanvasRenderingContext2D; viewport: unknown }) => { promise: Promise<unknown>; cancel: () => void } }>
  destroy?: () => Promise<void>
}

const props = defineProps<{ materialId: string }>()
const { t } = useI18n()
const store = useProjectMaterialStore()

const detail = computed(() => store.details[props.materialId])
const summary = computed(() => store.items.find((item) => item.id === props.materialId))
const kind = computed(() => getMaterialKind(detail.value || summary.value || {}))
const isLegacyDoc = computed(() => {
  const filename = (detail.value?.originalFilename || summary.value?.originalFilename || '').toLowerCase()
  const contentType = (detail.value?.contentType || summary.value?.contentType || '').toLowerCase()
  return filename.endsWith('.doc') || (contentType.includes('msword') && !filename.endsWith('.docx'))
})

const phase = ref<'loading' | 'ready' | 'error' | 'unsupported'>('loading')
const previewError = ref('')
const downloading = ref(false)
const downloadError = ref('')

let loadSequence = 0
let disposed = false
let pdfDoc: PdfDocumentLike | null = null
let pdfLoadingTask: { destroy?: () => Promise<void> } | null = null
let pdfRenderTask: { promise: Promise<unknown>; cancel: () => void } | null = null
let renderSequence = 0
let imageObjectUrl = ''

const pdfCanvas = ref<HTMLCanvasElement>()
const pdfStage = ref<HTMLElement>()
const pageNum = ref(1)
const numPages = ref(0)
const zoomFactor = ref(100)
const fitWidth = ref(true)
const displayScalePercent = ref(100)

const wordHtml = ref('')
const wordPaper = ref<HTMLElement>()
const wordZoom = ref(85)
const outlineItems = ref<Array<{ id: string; text: string }>>([])

let workbookBuffer: ArrayBuffer | null = null
const workbook = ref<WorkbookPreviewData | null>(null)
const activeSheet = ref(0)
const selectedRef = ref('A1')
const selectedFormulaOrValue = ref('')
const sheetQuery = ref('')

const imageUrl = ref('')
const imageZoom = ref(100)

const columnCount = computed(() => Math.min(PREVIEW_MAX_COLS, Math.max(1, ...(workbook.value?.activeSheet.rows.map((row) => row.length) ?? [1]))))
const visibleRows = computed(() => Array.from({ length: workbook.value?.activeSheet.rows.length ?? 0 }, (_, r) => Array.from({ length: columnCount.value }, (_, c) => workbook.value?.activeSheet.rows[r]?.[c] ?? '')))
const matchCount = computed(() => {
  const q = sheetQuery.value.trim().toLowerCase()
  if (!q) return 0
  return visibleRows.value.flat().filter((cell) => cell.toLowerCase().includes(q)).length
})

function columnLabel(index: number): string {
  let n = index + 1
  let out = ''
  while (n > 0) { const rem = (n - 1) % 26; out = String.fromCharCode(65 + rem) + out; n = Math.floor((n - 1) / 26) }
  return out
}

function cellRef(row: number, col: number): string { return `${columnLabel(col)}${row + 1}` }

function selectCell(ref: string, value: string) {
  selectedRef.value = ref
  selectedFormulaOrValue.value = workbook.value?.activeSheet.formulas[ref] || value
}

onMounted(() => { void loadPreview() })
onBeforeUnmount(() => {
  disposed = true
  loadSequence += 1
  renderSequence += 1
  releasePdfResources()
  if (imageObjectUrl) URL.revokeObjectURL(imageObjectUrl)
})

async function resolveDetail() {
  if (store.details[props.materialId]) return store.details[props.materialId]
  const loaded = await store.open(props.materialId)
  return loaded || store.details[props.materialId]
}

async function loadPreview() {
  const seq = ++loadSequence
  phase.value = 'loading'
  previewError.value = ''
  downloadError.value = ''
  disposePdf()
  clearImageUrl()
  try {
    const material = await resolveDetail()
    if (disposed || seq !== loadSequence) return
    if (!material) throw new Error(store.detailError || t('mat.previewFailed'))

    if (isLegacyDoc.value || getMaterialKind(material) === 'other') {
      phase.value = 'unsupported'
      return
    }
    const result = await downloadProjectMaterialRequest(material.projectId || store.projectId, props.materialId)
    if (disposed || seq !== loadSequence) return
    const materialKind = getMaterialKind(material)
    if (materialKind === 'pdf') await loadPdf(result.blob)
    else if (materialKind === 'word') await loadWord(result.blob)
    else if (materialKind === 'excel') await loadWorkbook(result.blob, 0)
    else if (materialKind === 'image') loadImage(result.blob)
    else phase.value = 'unsupported'
  } catch (error) {
    if (disposed || seq !== loadSequence) return
    previewError.value = error instanceof Error && error.message ? error.message : t('mat.previewFailed')
    phase.value = 'error'
  }
}

function disposePdf() {
  releasePdfResources()
  numPages.value = 0
}

function releasePdfResources() {
  pdfRenderTask?.cancel()
  pdfRenderTask = null
  const task = pdfLoadingTask
  const doc = pdfDoc
  pdfLoadingTask = null
  pdfDoc = null
  try {
    const target = typeof task?.destroy === 'function' ? task : typeof doc?.destroy === 'function' ? doc : null
    if (target?.destroy) void Promise.resolve(target.destroy()).catch(() => undefined)
  } catch {
    // Unmount and transition cleanup must never throw.
  }
}

function clearImageUrl() {
  if (imageObjectUrl) URL.revokeObjectURL(imageObjectUrl)
  imageObjectUrl = ''
  imageUrl.value = ''
}

async function loadPdf(blob: Blob) {
  const data = new Uint8Array(await blob.arrayBuffer())
  const pdfjs = await import('pdfjs-dist')
  pdfjs.GlobalWorkerOptions.workerSrc = pdfWorkerUrl
  const loadingTask = pdfjs.getDocument({ data })
  pdfLoadingTask = loadingTask as unknown as { destroy?: () => Promise<void> }
  const doc = (await loadingTask.promise) as unknown as PdfDocumentLike
  if (disposed) { releasePdfResources(); return }
  pdfDoc = doc
  pageNum.value = 1
  numPages.value = doc.numPages
  zoomFactor.value = 100
  fitWidth.value = true
  phase.value = 'ready'
  await nextTick()
  await renderPdfPage()
}

async function renderPdfPage() {
  if (!pdfDoc || !pdfCanvas.value || phase.value !== 'ready') return
  const token = ++renderSequence
  pdfRenderTask?.cancel()
  try {
    const page = await pdfDoc.getPage(pageNum.value)
    if (token !== renderSequence || !pdfDoc) return
    const base = page.getViewport({ scale: 1 })
    const stageWidth = pdfStage.value?.clientWidth || 720
    const baseScale = fitWidth.value ? Math.max(0.4, Math.min((stageWidth - 72) / base.width, 1.6)) : 1
    const effectiveScale = baseScale * (zoomFactor.value / 100)
    displayScalePercent.value = Math.round(effectiveScale * 100)
    const viewport = page.getViewport({ scale: effectiveScale })
    const canvas = pdfCanvas.value
    canvas.width = Math.max(1, Math.round(viewport.width))
    canvas.height = Math.max(1, Math.round(viewport.height))
    let context: CanvasRenderingContext2D | null = null
    try { context = canvas.getContext('2d') } catch { context = null }
    const task = page.render({ canvasContext: context as CanvasRenderingContext2D, viewport })
    pdfRenderTask = task
    await task.promise
  } catch (error) {
    if ((error as { name?: string })?.name === 'RenderingCancelledException') return
    if (token === renderSequence) { previewError.value = t('mat.previewFailed'); phase.value = 'error' }
  }
}

function changePage(delta: number) {
  const next = Math.min(Math.max(1, pageNum.value + delta), numPages.value)
  if (next === pageNum.value) return
  pageNum.value = next
  void renderPdfPage()
}

function goToPage(page: number) {
  pageNum.value = Math.min(Math.max(1, page), numPages.value)
  void renderPdfPage()
}

function zoomPdf(delta: number) {
  fitWidth.value = false
  zoomFactor.value = Math.min(200, Math.max(50, zoomFactor.value + delta))
  void renderPdfPage()
}

async function resetPdfFit() {
  fitWidth.value = true
  zoomFactor.value = 100
  await renderPdfPage()
}

async function loadWord(blob: Blob) {
  wordHtml.value = await parseWordPreviewHtml(await blob.arrayBuffer())
  wordZoom.value = 85
  phase.value = 'ready'
  await nextTick()
  outlineItems.value = []
  const headings = wordPaper.value?.querySelectorAll('h1, h2') ?? []
  outlineItems.value = Array.from(headings).slice(0, 40).map((heading, index) => {
    const id = `word-heading-${index}`
    heading.setAttribute('id', id)
    return { id, text: heading.textContent || `${index + 1}` }
  })
}

function scrollToHeading(id: string) { wordPaper.value?.querySelector(`#${CSS.escape(id)}`)?.scrollIntoView({ behavior: 'smooth', block: 'start' }) }

async function loadWorkbook(blob: Blob, index: number) {
  workbookBuffer = await blob.arrayBuffer()
  activeSheet.value = index
  workbook.value = await parseWorkbookPreview(workbookBuffer.slice(0), index)
  selectedRef.value = 'A1'
  selectedFormulaOrValue.value = workbook.value.activeSheet.rows[0]?.[0] || ''
  phase.value = 'ready'
}

let sheetParseSequence = 0
watch(activeSheet, (index) => { void switchSheet(index) })
async function switchSheet(index: number) {
  if (!workbookBuffer || !workbook.value || Number.isNaN(index) || workbook.value.activeIndex === index) return
  const seq = ++sheetParseSequence
  const parsed = await parseWorkbookPreview(workbookBuffer.slice(0), index)
  if (!workbookBuffer || seq !== sheetParseSequence) return
  workbook.value = parsed
  selectCell('A1', parsed.activeSheet.rows[0]?.[0] || '')
}

function loadImage(blob: Blob) {
  clearImageUrl()
  imageObjectUrl = URL.createObjectURL(blob)
  imageUrl.value = imageObjectUrl
  phase.value = 'ready'
}

async function downloadOriginal() {
  if (downloading.value) return
  downloading.value = true
  downloadError.value = ''
  try {
    const projectId = detail.value?.projectId || summary.value?.projectId || store.projectId
    const result = await downloadProjectMaterialRequest(projectId, props.materialId)
    saveBlobAsFile(result.blob, result.filename)
  } catch {
    downloadError.value = t('mat.previewFailed')
  } finally {
    downloading.value = false
  }
}
</script>

<template>
  <div class="attachment-preview">
    <ListSkeleton v-if="phase === 'loading'" variant="row" :count="4" class="preview-skeleton" />

    <div v-else-if="phase === 'error'" class="preview-state" role="alert">
      <strong>{{ t('mat.previewFailed') }}</strong>
      <p>{{ previewError }}</p>
      <div class="state-actions">
        <ElButton type="primary" plain :icon="RefreshRight" @click="loadPreview">{{ t('mat.retryPreview') }}</ElButton>
        <ElButton :icon="Download" :loading="downloading" :disabled="downloading" @click="downloadOriginal">{{ t('mat.downloadOriginal') }}</ElButton>
      </div>
    </div>

    <div v-else-if="phase === 'unsupported'" class="preview-state">
      <strong>{{ isLegacyDoc ? t('mat.legacyDocTitle') : t('mat.otherUnsupportedTitle') }}</strong>
      <p>{{ isLegacyDoc ? t('mat.legacyDocDesc') : t('mat.otherUnsupportedDesc') }}</p>
      <ElButton type="primary" plain :icon="Download" :loading="downloading" :disabled="downloading" @click="downloadOriginal">{{ t('mat.downloadOriginal') }}</ElButton>
    </div>

    <template v-else>
      <div v-if="downloadError" class="inline-error" role="alert">{{ downloadError }}</div>

      <template v-if="kind === 'pdf'">
        <div class="preview-subbar">
          <div class="subbar-group">
            <ElButton size="small" :disabled="pageNum <= 1" @click="changePage(-1)">‹</ElButton>
            <span class="page-indicator mono">{{ pageNum }} / {{ numPages }}</span>
            <ElButton size="small" data-testid="pdf-next-page" :disabled="pageNum >= numPages" @click="changePage(1)">›</ElButton>
            <span class="subbar-sep"></span>
            <ElButton size="small" :icon="ZoomOut" :aria-label="t('mat.zoomOut')" @click="zoomPdf(-10)" />
            <span class="mono zoom-label">{{ displayScalePercent }}%</span>
            <ElButton size="small" :icon="ZoomIn" :aria-label="t('mat.zoomIn')" @click="zoomPdf(10)" />
            <ElButton size="small" :class="{ 'is-fit-active': fitWidth }" @click="resetPdfFit">{{ t('mat.fitPage') }}</ElButton>
          </div>
          <span class="mono subbar-note">{{ formatFileSize(detail?.fileSize) }}</span>
        </div>
        <div class="pdf-layout">
          <aside class="pdf-thumbs" :aria-label="t('mat.pdfPages')">
            <span class="rail-label">{{ t('mat.pdfPages') }}</span>
            <button v-for="p in numPages" :key="p" type="button" class="thumb-btn" :class="{ active: p === pageNum }" :data-thumb-page="p" @click="goToPage(p)">
              <span class="mini-paper" aria-hidden="true"><i></i><i></i><i></i></span><span class="mono">{{ p }}</span>
            </button>
          </aside>
          <div ref="pdfStage" class="pdf-stage"><canvas ref="pdfCanvas" data-testid="pdf-canvas" class="pdf-canvas"></canvas></div>
        </div>
      </template>

      <template v-else-if="kind === 'word'">
        <div class="preview-subbar">
          <div class="subbar-group">
            <ElButton size="small" :icon="ZoomOut" :aria-label="t('mat.zoomOut')" @click="wordZoom = Math.max(60, wordZoom - 10)" />
            <span class="mono zoom-label">{{ wordZoom }}%</span>
            <ElButton size="small" :icon="ZoomIn" :aria-label="t('mat.zoomIn')" @click="wordZoom = Math.min(150, wordZoom + 10)" />
          </div>
        </div>
        <div class="word-layout">
          <aside v-if="outlineItems.length" class="word-outline">
            <span class="rail-label">{{ t('mat.wordOutline') }}</span>
            <button v-for="item in outlineItems" :key="item.id" type="button" class="outline-btn" @click="scrollToHeading(item.id)">{{ item.text }}</button>
          </aside>
          <div class="word-stage">
            <article ref="wordPaper" class="word-paper markdown-body" :style="{ zoom: wordZoom / 100 }" v-html="wordHtml"></article>
          </div>
        </div>
      </template>

      <template v-else-if="kind === 'excel' && workbook">
        <div class="preview-subbar sheet-subbar">
          <ElRadioGroup v-model="activeSheet" size="small">
            <ElRadioButton v-for="(name, index) in workbook.sheets" :key="name" :value="index" :data-sheet-index="index">{{ name }}</ElRadioButton>
          </ElRadioGroup>
          <div class="sheet-search">
            <ElInput v-model="sheetQuery" size="small" clearable :prefix-icon="Search" :placeholder="t('mat.sheetSearchPh')" />
            <span v-if="sheetQuery.trim()" class="tool-text">{{ matchCount }}</span>
          </div>
        </div>
        <div class="formula-bar mono" data-testid="sheet-formula-bar" :aria-label="t('mat.cellFormulaAria')">
          <span class="cell-ref">{{ selectedRef }}</span><span class="fx">fx</span><span class="formula-text">{{ selectedFormulaOrValue }}</span>
        </div>
        <div class="sheet-scroll">
          <table class="sheet-grid">
            <thead><tr><th class="corner"></th><th v-for="c in columnCount" :key="c">{{ columnLabel(c - 1) }}</th></tr></thead>
            <tbody>
              <tr v-for="(row, r) in visibleRows" :key="r">
                <th class="row-num">{{ r + 1 }}</th>
                <td v-for="(cell, c) in row" :key="c" :data-cell-ref="cellRef(r, c)" :class="{ selected: selectedRef === cellRef(r, c), match: Boolean(sheetQuery.trim()) && cell.toLowerCase().includes(sheetQuery.trim().toLowerCase()) }" @click="selectCell(cellRef(r, c), cell)">{{ cell }}</td>
              </tr>
            </tbody>
          </table>
        </div>
        <p v-if="workbook.activeSheet.truncated" class="sheet-truncated">{{ t('mat.sheetTruncated') }}</p>
      </template>

      <div v-else-if="kind === 'image'" class="image-stage">
        <div class="preview-subbar image-bar"><ElButton size="small" :icon="ZoomOut" @click="imageZoom = Math.max(50, imageZoom - 10)" /><span class="mono">{{ imageZoom }}%</span><ElButton size="small" :icon="ZoomIn" @click="imageZoom = Math.min(200, imageZoom + 10)" /></div>
        <div class="image-canvas"><img :src="imageUrl" :alt="detail?.originalFilename || detail?.title" :style="{ width: `${imageZoom}%` }"></div>
      </div>
    </template>
  </div>
</template>

<style lang="scss" scoped>
.attachment-preview { flex: 1; min-height: 0; display: flex; flex-direction: column; overflow: hidden; background: var(--color-surface); }
.preview-skeleton { padding: 1.25rem; background: var(--color-surface); }
.preview-state { flex: 1; display: grid; place-content: center; justify-items: start; align-content: center; gap: 0.65rem; max-width: 32rem; margin: 0 auto; padding: 2rem; color: var(--color-text-secondary); font-size: var(--font-size-base); }
.preview-state strong { color: var(--color-text-primary); font-size: var(--font-size-md); }.preview-state p { margin: 0; line-height: 1.65; }.state-actions { display: flex; gap: 0.5rem; margin-top: 0.4rem; }
.inline-error { padding: 0.5rem 1rem; background: var(--color-danger-soft); color: var(--color-danger-ink); font-size: var(--font-size-sm); }
.preview-subbar { min-height: 2.75rem; display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem; padding: 0.35rem 1rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface); flex-shrink: 0; }
.subbar-group { display: flex; align-items: center; flex-wrap: wrap; gap: 0.25rem; }.subbar-group :deep(.el-button + .el-button) { margin-left: 0.15rem; }.subbar-group .is-fit-active { border-color: var(--color-accent-line); background: var(--color-accent-soft); color: var(--color-accent-strong); font-weight: 600; }
.page-indicator { min-width: 3.5rem; text-align: center; font-size: var(--font-size-sm); font-variant-numeric: tabular-nums; }.mono { font-family: var(--font-mono); font-variant-numeric: tabular-nums; }
.zoom-label { min-width: 3.2rem; text-align: center; font-size: var(--font-size-xs); color: var(--color-text-secondary); }.subbar-sep { width: 1px; height: 1.1rem; margin: 0 0.3rem; background: var(--color-border); }.subbar-note { color: var(--color-text-muted); font-size: var(--font-size-xs); }
.pdf-layout { flex: 1; min-height: 0; display: flex; overflow: hidden; background: var(--color-preview-canvas); }
.pdf-thumbs { width: 5.5rem; flex-shrink: 0; overflow-y: auto; padding: 0.6rem 0.45rem; display: flex; flex-direction: column; align-items: stretch; gap: 0.4rem; background: var(--color-surface); border-right: 1px solid var(--color-border); }
.rail-label { color: var(--color-text-muted); font-size: var(--font-size-xs); padding: 0 0.25rem 0.25rem; }
.thumb-btn { display: grid; justify-items: center; gap: 0.2rem; padding: 0.4rem 0.2rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface-inset); color: var(--color-text-muted); font-size: var(--font-size-xs); cursor: pointer; }
.thumb-btn.active { border-color: var(--color-accent); background: var(--color-accent-soft); color: var(--color-accent-strong); font-weight: 600; }
.mini-paper { width: 2.6rem; height: 3.2rem; display: grid; align-content: start; gap: 0.3rem; padding: 0.4rem 0.3rem; background: var(--color-paper); border: 1px solid var(--color-border-strong); }.mini-paper i { display: block; height: 2px; background: var(--color-border-strong); }
.pdf-stage { flex: 1; min-width: 0; overflow: auto; display: flex; justify-content: center; align-items: flex-start; padding: 1.15rem; }
.pdf-canvas { flex-shrink: 0; background: var(--color-paper); box-shadow: var(--shadow-paper-sheet); }
.word-layout { flex: 1; min-height: 0; display: flex; overflow: hidden; background: var(--color-preview-canvas); }
.word-outline { width: 11rem; flex-shrink: 0; overflow-y: auto; padding: 0.85rem 0.65rem; display: grid; align-content: start; gap: 0.2rem; background: var(--color-surface); border-right: 1px solid var(--color-border); }
.outline-btn { border: 0; border-radius: var(--radius-sm); background: transparent; padding: 0.4rem 0.5rem; text-align: left; color: var(--color-text-secondary); font-size: var(--font-size-sm); cursor: pointer; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }.outline-btn:hover { background: var(--color-accent-soft); color: var(--color-accent-strong); }
.word-stage { flex: 1; min-width: 0; overflow: auto; padding: 1.2rem; display: flex; justify-content: center; align-items: flex-start; }
.word-paper { width: 34rem; max-width: 100%; flex-shrink: 0; padding: 2rem 2.4rem; background: var(--color-paper); box-shadow: var(--shadow-paper-sheet); color: var(--color-text-primary); font-size: var(--font-size-base); line-height: 1.75; }
.word-paper :deep(h1), .word-paper :deep(h2), .word-paper :deep(h3) { color: var(--color-text-primary); line-height: 1.4; margin: 0.85rem 0 0.45rem; }.word-paper :deep(h1) { font-size: var(--font-size-doc-h1); }.word-paper :deep(h2) { font-size: var(--font-size-doc-h2); }.word-paper :deep(table) { width: 100%; border-collapse: collapse; margin: 0.7rem 0; font-size: var(--font-size-sm); }.word-paper :deep(th), .word-paper :deep(td) { border: 1px solid var(--color-border-strong); padding: 0.4rem 0.5rem; text-align: left; }.word-paper :deep(th) { background: var(--color-surface-inset); }.word-paper :deep(blockquote) { margin: 0.7rem 0; padding: 0.5rem 0.75rem; border-left: 3px solid var(--color-accent); background: var(--color-accent-soft); }.word-paper :deep(img) { max-width: 100%; }
.sheet-subbar { gap: 0.75rem; }.sheet-subbar :deep(.el-radio-group) { flex-wrap: wrap; }.sheet-search { display: flex; align-items: center; gap: 0.4rem; }.sheet-search :deep(.el-input) { width: 13rem; }.tool-text { font-size: var(--font-size-xs); color: var(--color-text-muted); }
.formula-bar { height: 2.1rem; flex-shrink: 0; display: flex; align-items: center; border-bottom: 1px solid var(--color-border); font-size: var(--font-size-sm); }
.cell-ref { width: 4.2rem; align-self: stretch; display: grid; place-items: center; border-right: 1px solid var(--color-border); color: var(--color-accent-strong); font-weight: 600; }.fx { padding: 0 0.65rem; color: var(--color-text-muted); font-style: italic; }.formula-text { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--color-text-primary); }
.sheet-scroll { flex: 1; min-height: 0; overflow: auto; padding-right: 0.85rem; background: var(--color-surface); }
.sheet-grid { width: 100%; table-layout: fixed; border-collapse: collapse; font-size: var(--font-size-sm); }
.sheet-grid th { position: sticky; top: 0; z-index: 1; height: 1.8rem; background: var(--color-surface-inset); border: 1px solid var(--color-border); color: var(--color-text-muted); font-size: var(--font-size-xs); font-weight: 600; }
.sheet-grid th.corner, .sheet-grid th.row-num { left: 0; z-index: 2; width: 2.5rem; background: var(--color-surface-inset); position: sticky; }
.sheet-grid th.row-num { position: sticky; color: var(--color-text-muted); font-weight: 400; }
.sheet-grid td { height: 2rem; padding: 0 0.55rem; border: 1px solid var(--color-border); color: var(--color-text-secondary); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; cursor: cell; font-variant-numeric: tabular-nums; }
.sheet-grid td.selected { outline: 2px solid var(--color-accent); outline-offset: -2px; background: var(--color-accent-soft); color: var(--color-text-primary); }.sheet-grid td.match { background: var(--color-warning-soft); color: var(--color-text-primary); }
.sheet-truncated { margin: 0; padding: 0.4rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: var(--font-size-xs); }
.image-stage { flex: 1; min-height: 0; display: flex; flex-direction: column; background: var(--color-preview-canvas); }.image-bar { justify-content: center; gap: 0.5rem; }.image-canvas { flex: 1; overflow: auto; padding: 1.5rem; display: flex; justify-content: center; align-items: flex-start; }.image-canvas img { max-width: none; height: auto; background: var(--color-paper); box-shadow: var(--shadow-paper-sheet); }
</style>

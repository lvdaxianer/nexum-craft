<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Clock, Document, Download, TopRight } from '@element-plus/icons-vue'
import { useI18n } from '@/i18n'
import { renderMarkdown } from '@/components/editor/markdown'
import {
  downloadPublicArticleShareRequest,
  getPublicArticleShareRequest,
  type PublicArticleShare,
} from '@/modules/session/public-article-share-api'
import { PREVIEW_MAX_COLS, PREVIEW_MAX_ROWS, parseWordPreviewHtml, parseWorkbookPreview, type WorkbookPreviewData } from '@/modules/project-material/utils/material-preview'
import ShareCodeViewer from '@/modules/session/components/ShareCodeViewer.vue'
import { columnLabel, decodePreviewBytes, fileExtension, parseDelimitedText, resolveCodeLanguage } from '@/modules/session/utils/share-preview'

const route = useRoute()
const { t } = useI18n()
const article = ref<PublicArticleShare | null>(null)
const loading = ref(false)
const previewLoading = ref(false)
const sheetSwitching = ref(false)
const error = ref('')
const previewError = ref('')
const requestSerial = ref(0)
const token = computed(() => String(route.params.token ?? ''))
const textContent = ref('')
const renderedContent = computed(() => renderMarkdown(textContent.value))
const isTextPreview = computed(() => article.value?.previewKind === 'TEXT')
const isMarkdownPreview = computed(() => article.value?.previewKind === 'MARKDOWN')
const isPdfPreview = computed(() => article.value?.previewKind === 'PDF')
const isDocxPreview = computed(() => article.value?.previewKind === 'DOCX')
const isXlsxPreview = computed(() => article.value?.previewKind === 'XLSX')
const isImagePreview = computed(() => article.value?.previewKind === 'IMAGE')
const isBinaryPreview = computed(() => article.value?.previewKind === 'BINARY')
const canPreview = computed(() => Boolean(article.value && !isBinaryPreview.value))

const extension = computed(() => fileExtension(article.value?.fileName ?? ''))
const isCsvPreview = computed(() => isTextPreview.value && (
  extension.value === 'csv' || extension.value === 'tsv'
  || Boolean(article.value?.contentType.includes('csv') || article.value?.contentType.includes('tab-separated-values'))
))
const textLanguage = computed(() => resolveCodeLanguage(article.value?.fileName ?? '', article.value?.contentType ?? ''))
const isLegacyDoc = computed(() => extension.value === 'doc' || article.value?.contentType === 'application/msword')
const csvData = computed(() => isCsvPreview.value ? parseDelimitedText(textContent.value, article.value?.fileName ?? 'data.csv') : null)
const csvHeader = computed(() => csvData.value?.rows[0] ?? [])
const csvBodyRows = computed(() => csvData.value?.rows.slice(1) ?? [])

const markdownMode = ref<'preview' | 'source'>('preview')
const csvMode = ref<'table' | 'raw'>('table')
const wordHtml = ref('')
const previewBlobUrl = ref('')
const workbook = ref<WorkbookPreviewData | null>(null)
let workbookBuffer: ArrayBuffer | null = null
let objectUrl = ''
let disposed = false

const workbookColumns = computed(() => Math.max(1, ...(workbook.value?.activeSheet.rows.map((row) => row.length) ?? [1])))

const fileBadge = computed(() => {
  const ext = extension.value
  if (isPdfPreview.value) return { label: 'PDF', tone: 'pdf' }
  if (isDocxPreview.value || ext === 'doc') return { label: isDocxPreview.value ? 'DOCX' : 'DOC', tone: 'doc' }
  if (isXlsxPreview.value || isCsvPreview.value) return { label: ext.toUpperCase(), tone: 'xls' }
  if (isMarkdownPreview.value) return { label: 'MD', tone: 'md' }
  if (isImagePreview.value) return { label: ext.toUpperCase() || 'IMG', tone: 'plain' }
  if (isTextPreview.value) {
    if (textLanguage.value === 'xml') return { label: article.value?.fileName.toLowerCase() === 'pom.xml' ? 'POM' : 'XML', tone: 'code' }
    if (textLanguage.value !== 'text') return { label: ext.toUpperCase() || textLanguage.value.toUpperCase(), tone: 'code' }
    return { label: 'TXT', tone: 'plain' }
  }
  return { label: ext ? ext.toUpperCase() : 'FILE', tone: 'plain' }
})

/** 预览字节统一走当前页面同源路径，避免 publicBaseUrl 与访问地址不一致引发跨域或下载失败。 */
const previewFetchUrl = computed(() => {
  const fallback = `/api/v1/public/article-shares/${encodeURIComponent(token.value)}/download`
  const raw = article.value?.downloadUrl
  if (!raw) return fallback
  try {
    const parsed = new URL(raw, window.location.origin)
    return `${parsed.pathname}${parsed.search}` || fallback
  } catch {
    return fallback
  }
})

async function loadArticle(): Promise<void> {
  const currentToken = token.value
  const requestId = ++requestSerial.value
  disposePreview()
  article.value = null
  error.value = ''
  previewError.value = ''
  if (!currentToken) {
    error.value = t('publicShare.invalid')
    return
  }
  loading.value = true
  try {
    const result = await getPublicArticleShareRequest(currentToken)
    if (requestId !== requestSerial.value || currentToken !== token.value) return
    article.value = result
    textContent.value = result.content ?? ''
    await loadPreview(result, requestId)
  } catch (requestError) {
    if (requestId === requestSerial.value && currentToken === token.value) {
      error.value = requestError instanceof Error ? requestError.message : t('publicShare.loadFailed')
    }
  } finally {
    if (requestId === requestSerial.value && currentToken === token.value) loading.value = false
  }
}

async function loadPreview(result: PublicArticleShare, requestId: number): Promise<void> {
  if (!canPreview.value) return
  if ((isMarkdownPreview.value || isTextPreview.value) && result.content !== null) return
  if (!result.downloadUrl) {
    previewError.value = t('publicShare.previewUnavailable')
    return
  }
  previewLoading.value = true
  try {
    const blob = await downloadPublicArticleShareRequest(previewFetchUrl.value)
    if (disposed || requestId !== requestSerial.value) return
    if (isDocxPreview.value) {
      wordHtml.value = await parseWordPreviewHtml(await blob.arrayBuffer())
    } else if (isXlsxPreview.value) {
      const buffer = await blob.arrayBuffer()
      if (disposed || requestId !== requestSerial.value) return
      workbookBuffer = buffer
      workbook.value = await parseWorkbookPreview(buffer, 0)
    } else if (isPdfPreview.value) {
      const pdfBlob = new Blob([await blob.arrayBuffer()], { type: 'application/pdf' })
      if (disposed || requestId !== requestSerial.value) return
      objectUrl = URL.createObjectURL(pdfBlob)
      previewBlobUrl.value = objectUrl
    } else if (isImagePreview.value) {
      objectUrl = URL.createObjectURL(blob)
      previewBlobUrl.value = objectUrl
    } else if (isMarkdownPreview.value || isTextPreview.value) {
      textContent.value = decodePreviewBytes(await blob.arrayBuffer())
    }
  } catch (previewRequestError) {
    if (requestId === requestSerial.value) previewError.value = previewRequestError instanceof Error ? previewRequestError.message : t('publicShare.previewFailed')
  } finally {
    if (requestId === requestSerial.value) previewLoading.value = false
  }
}

async function selectSheet(index: number): Promise<void> {
  if (!workbookBuffer || sheetSwitching.value || index === workbook.value?.activeIndex) return
  sheetSwitching.value = true
  try {
    workbook.value = await parseWorkbookPreview(workbookBuffer, index)
  } catch (switchError) {
    previewError.value = switchError instanceof Error ? switchError.message : t('publicShare.previewFailed')
  } finally {
    sheetSwitching.value = false
  }
}

function cellFormula(rowIndex: number, columnIndex: number): string {
  const address = `${columnLabel(columnIndex)}${rowIndex + 1}`
  return workbook.value?.activeSheet.formulas[address] ?? ''
}

function disposePreview(): void {
  if (objectUrl) URL.revokeObjectURL(objectUrl)
  objectUrl = ''
  previewBlobUrl.value = ''
  wordHtml.value = ''
  workbook.value = null
  workbookBuffer = null
  previewLoading.value = false
  sheetSwitching.value = false
  textContent.value = ''
  markdownMode.value = 'preview'
  csvMode.value = 'table'
}

function formatExpiry(value: string): string {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString()
}

function formatFileSize(value: number): string {
  if (!Number.isFinite(value) || value < 1024) return `${Math.max(0, value)} B`
  const units = ['KB', 'MB', 'GB']
  let size = value / 1024
  let index = 0
  while (size >= 1024 && index < units.length - 1) { size /= 1024; index += 1 }
  return `${size.toFixed(size >= 10 ? 0 : 1)} ${units[index]}`
}

onMounted(() => { void loadArticle() })
onBeforeUnmount(() => { disposed = true; requestSerial.value += 1; disposePreview() })
watch(token, () => { void loadArticle() })
</script>

<template>
  <main class="public-share-page" data-testid="public-article-share-page">
    <div class="public-share-page__shell">
      <header class="public-share-page__brand">
        <span class="public-share-page__mark" aria-hidden="true">云</span>
        <span>{{ t('brand.name') }}</span>
        <span class="public-share-page__eyebrow">{{ t('publicShare.eyebrow') }}</span>
      </header>

      <div v-if="loading" class="public-share-page__state" data-testid="public-share-loading" role="status">{{ t('publicShare.loading') }}</div>
      <div v-else-if="error" class="public-share-page__state public-share-page__state--error" data-testid="public-share-error" role="alert">
        <strong>{{ t('publicShare.unavailable') }}</strong>
        <p>{{ error }}</p>
        <button type="button" data-testid="public-share-retry" @click="loadArticle">{{ t('publicShare.retry') }}</button>
      </div>
      <article v-else-if="article" class="public-article" data-testid="public-article">
        <header class="public-article__header">
          <div class="public-article__heading">
            <div class="public-article__heading-main">
              <div class="public-article__eyebrow-row">
                <p>{{ t('publicShare.snapshot') }}</p>
                <span class="public-article__type-badge" :class="`is-${fileBadge.tone}`">{{ fileBadge.label }}</span>
              </div>
              <h1 :title="article.title">{{ article.title }}</h1>
              <time :datetime="article.expiresAt"><Clock aria-hidden="true" />{{ t('publicShare.expiresAt', { date: formatExpiry(article.expiresAt) }) }}</time>
            </div>
            <a v-if="article.downloadUrl" class="public-article__download" data-testid="public-share-download" :href="article.downloadUrl" download>
              <Download aria-hidden="true" />
              <span>{{ t('publicShare.download') }}</span>
            </a>
          </div>
          <div class="public-article__file-meta" data-testid="public-share-file-meta">
            <span class="public-article__meta-name">{{ article.fileName }}</span>
            <span>{{ formatFileSize(article.fileSize) }}</span>
            <span>{{ article.contentType }}</span>
          </div>
        </header>

        <div v-if="previewLoading" class="public-share-page__preview-state" data-testid="public-share-preview-loading" role="status">
          <span class="public-share-page__spinner" aria-hidden="true"></span>
          {{ t('publicShare.previewLoading') }}
        </div>
        <div v-else-if="previewError" class="public-share-page__preview-state public-share-page__preview-state--error" data-testid="public-share-preview-error" role="alert">
          <strong>{{ t('publicShare.previewFailed') }}</strong>
          <p>{{ previewError }}</p>
          <button type="button" class="public-share-page__retry-btn" data-testid="public-preview-retry" @click="loadArticle">{{ t('publicShare.retry') }}</button>
        </div>

        <!-- renderMarkdown 先转义原始 HTML，并只生成安全的 https/mailto 链接。 -->
        <template v-else-if="isMarkdownPreview">
          <div class="public-preview-bar">
            <div class="public-preview-bar__tabs" role="group" :aria-label="t('publicShare.modePreview')">
              <button type="button" :class="{ 'is-active': markdownMode === 'preview' }" :aria-pressed="markdownMode === 'preview'" data-testid="public-md-mode-preview" @click="markdownMode = 'preview'">{{ t('publicShare.modePreview') }}</button>
              <button type="button" :class="{ 'is-active': markdownMode === 'source' }" :aria-pressed="markdownMode === 'source'" data-testid="public-md-mode-source" @click="markdownMode = 'source'">{{ t('publicShare.modeSource') }}</button>
            </div>
          </div>
          <!-- eslint-disable-next-line vue/no-v-html -->
          <div v-if="markdownMode === 'preview'" class="public-article__body markdown-body" data-testid="public-article-content" v-html="renderedContent" />
          <ShareCodeViewer
            v-else
            :source="textContent"
            language="text"
            :file-name="article.fileName"
            :content-type="article.contentType"
            test-id="public-markdown-source"
          />
        </template>

        <ShareCodeViewer
          v-else-if="isTextPreview && !isCsvPreview"
          :source="textContent"
          :language="textLanguage"
          :file-name="article.fileName"
          :content-type="article.contentType"
          test-id="public-text-content"
        />

        <template v-else-if="isCsvPreview && csvData">
          <div class="public-preview-bar">
            <div class="public-preview-bar__tabs" role="group" :aria-label="t('publicShare.modeTable')">
              <button type="button" :class="{ 'is-active': csvMode === 'table' }" :aria-pressed="csvMode === 'table'" data-testid="public-csv-mode-table" @click="csvMode = 'table'">{{ t('publicShare.modeTable') }}</button>
              <button type="button" :class="{ 'is-active': csvMode === 'raw' }" :aria-pressed="csvMode === 'raw'" data-testid="public-csv-mode-raw" @click="csvMode = 'raw'">{{ t('publicShare.modeRaw') }}</button>
            </div>
            <span class="public-preview-bar__hint">{{ t('publicShare.lineCount', { count: csvData.totalRows }) }}</span>
          </div>
          <div v-if="csvMode === 'table'" class="public-article__workbook" data-testid="public-csv-preview">
            <p v-if="csvData.truncated" class="public-preview-note">{{ t('publicShare.tableTruncated', { rows: 500, cols: 60 }) }}</p>
            <div class="public-sheet-table-wrap">
              <table v-if="csvData.rows.length" class="public-sheet-table">
                <thead>
                  <tr><th class="is-corner" aria-hidden="true"></th><th v-for="(cell, index) in csvHeader" :key="index">{{ cell }}</th></tr>
                </thead>
                <tbody>
                  <tr v-for="(row, rowIndex) in csvBodyRows" :key="rowIndex">
                    <th class="is-row-no" scope="row">{{ rowIndex + 1 }}</th>
                    <td v-for="(_, cellIndex) in csvHeader" :key="cellIndex">{{ row[cellIndex] ?? '' }}</td>
                  </tr>
                </tbody>
              </table>
              <p v-else class="public-preview-empty">{{ t('publicShare.emptyFile') }}</p>
            </div>
          </div>
          <ShareCodeViewer
            v-else
            :source="textContent"
            language="text"
            :file-name="article.fileName"
            :content-type="article.contentType"
          />
        </template>

        <template v-else-if="isPdfPreview">
          <div v-if="previewBlobUrl" class="public-preview-bar">
            <span class="public-preview-bar__hint">PDF</span>
            <a class="public-preview-bar__action" :href="previewBlobUrl" target="_blank" rel="noopener noreferrer" data-testid="public-pdf-open-external">
              <span>{{ t('publicShare.openInNewTab') }}</span>
              <TopRight aria-hidden="true" />
            </a>
          </div>
          <iframe v-if="previewBlobUrl" class="public-article__pdf" data-testid="public-pdf-preview" :src="previewBlobUrl" :title="article.fileName" />
        </template>

        <div v-else-if="isDocxPreview" class="public-docx-canvas" data-testid="public-docx-preview">
          <div class="public-docx-canvas__paper">
            <!-- mammoth output is sanitized by the shared material preview utility. -->
            <!-- eslint-disable-next-line vue/no-v-html -->
            <div class="public-article__body public-article__word" v-html="wordHtml" />
          </div>
        </div>

        <div v-else-if="isXlsxPreview && workbook" class="public-article__workbook public-xlsx" data-testid="public-xlsx-preview">
          <div class="public-xlsx__bar">
            <div class="public-xlsx__tabs" role="tablist" :aria-label="t('publicShare.modeTable')">
              <button
                v-for="(name, index) in workbook.sheets"
                :key="`${name}-${index}`"
                type="button"
                role="tab"
                :aria-selected="index === workbook.activeIndex"
                :class="{ 'is-active': index === workbook.activeIndex }"
                :disabled="sheetSwitching"
                :data-testid="`public-xlsx-tab-${index}`"
                @click="selectSheet(index)"
              >{{ name || `${index + 1}` }}</button>
            </div>
            <span v-if="workbook.sheets.length" class="public-preview-bar__hint">{{ t('publicShare.sheetCount', { count: workbook.sheets.length }) }}</span>
          </div>
          <p v-if="workbook.activeSheet.truncated" class="public-preview-note">{{ t('publicShare.tableTruncated', { rows: PREVIEW_MAX_ROWS, cols: PREVIEW_MAX_COLS }) }}</p>
          <div class="public-sheet-table-wrap is-spreadsheet">
            <table v-if="workbook.activeSheet.rows.length" class="public-sheet-table">
              <thead>
                <tr>
                  <th class="is-corner" aria-hidden="true"></th>
                  <th v-for="colIndex in workbookColumns" :key="colIndex" class="is-col-label">{{ columnLabel(colIndex - 1) }}</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(row, rowIndex) in workbook.activeSheet.rows" :key="rowIndex">
                  <th class="is-row-no" scope="row">{{ rowIndex + 1 }}</th>
                  <td
                    v-for="colIndex in workbookColumns"
                    :key="colIndex"
                    :class="{ 'has-formula': Boolean(cellFormula(rowIndex, colIndex - 1)) }"
                    :title="cellFormula(rowIndex, colIndex - 1) || undefined"
                  >{{ row[colIndex - 1] || '' }}</td>
                </tr>
              </tbody>
            </table>
            <p v-else class="public-preview-empty">{{ t('publicShare.emptySheet') }}</p>
          </div>
        </div>

        <div v-else-if="isImagePreview && previewBlobUrl" class="public-article__body public-article__image-wrap" data-testid="public-image-preview">
          <img :src="previewBlobUrl" :alt="article.fileName" />
        </div>

        <div v-else class="public-share-page__preview-state public-binary-state" data-testid="public-binary-preview">
          <span class="public-binary-state__icon" aria-hidden="true"><Document /></span>
          <strong>{{ t('publicShare.binaryTitle') }}</strong>
          <p>{{ isLegacyDoc ? t('publicShare.legacyDocHint') : t('publicShare.binaryDescription') }}</p>
          <span class="public-binary-state__meta">{{ article.fileName }} · {{ formatFileSize(article.fileSize) }}</span>
          <a v-if="article.downloadUrl" class="public-article__download" :href="article.downloadUrl" download>
            <Download aria-hidden="true" />
            <span>{{ t('publicShare.download') }}</span>
          </a>
        </div>
      </article>
    </div>
  </main>
</template>

<style lang="scss" scoped>
.public-share-page { min-height: 100vh; background: var(--color-surface-inset); color: var(--color-text-primary); }
.public-share-page__shell { width: min(100% - 2rem, 74rem); margin: 0 auto; padding: 1.2rem 0 3rem; }
.public-share-page__brand { display: flex; align-items: center; gap: 0.5rem; color: var(--color-text-muted); font-size: 0.75rem; font-weight: 800; letter-spacing: 0.04em; }
.public-share-page__mark { display: grid; width: 1.8rem; height: 1.8rem; place-items: center; border-radius: 0.5rem; background: var(--color-accent); color: var(--color-on-accent); font-size: 0.95rem; }
.public-share-page__eyebrow { margin-left: 0.35rem; color: var(--color-accent); font-size: 0.62rem; letter-spacing: 0.12em; }
.public-share-page__state, .public-share-page__preview-state { display: grid; min-height: 46vh; gap: 0.6rem; place-content: center; justify-items: center; color: var(--color-text-muted); text-align: center; }
.public-share-page__state strong, .public-share-page__preview-state strong { color: var(--color-text-primary); font-size: 1rem; }
.public-share-page__state p, .public-share-page__preview-state p { max-width: 32rem; margin: 0; font-size: 0.8rem; line-height: 1.5; }
.public-share-page__state--error, .public-share-page__preview-state--error { color: var(--color-danger); }
.public-share-page__state button, .public-share-page__retry-btn { min-height: 2.2rem; margin-top: 0.3rem; padding: 0 0.95rem; border: 1px solid var(--color-accent); border-radius: var(--radius-sm); background: var(--color-accent); color: var(--color-on-accent); cursor: pointer; font: inherit; font-size: 0.75rem; font-weight: 700; }
.public-share-page__spinner { width: 1.6rem; height: 1.6rem; border: 2px solid var(--color-border); border-top-color: var(--color-accent); border-radius: 50%; animation: public-share-spin 700ms linear infinite; }

.public-article { margin-top: 1.5rem; overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-xl); background: var(--color-surface); box-shadow: var(--shadow-panel); }
.public-article__header { padding: clamp(1.2rem, 3vw, 2rem) clamp(1.1rem, 4vw, 2.5rem) 1.15rem; border-bottom: 1px solid var(--color-border); }
.public-article__heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 1.5rem; }
.public-article__heading-main { min-width: 0; }
.public-article__eyebrow-row { display: flex; align-items: center; gap: 0.55rem; margin-bottom: 0.5rem; }
.public-article__header .public-article__eyebrow-row p { margin: 0; color: var(--color-accent); font-size: 0.62rem; font-weight: 850; letter-spacing: 0.13em; text-transform: uppercase; }
.public-article__type-badge { padding: 0.16rem 0.48rem; border-radius: var(--radius-sm); font-size: 0.65rem; font-weight: 800; letter-spacing: 0.04em; }
.public-article__type-badge.is-pdf { background: var(--color-pdf-soft); color: var(--color-pdf-ink); }
.public-article__type-badge.is-doc { background: var(--color-doc-soft); color: var(--color-doc-ink); }
.public-article__type-badge.is-xls { background: var(--color-xls-soft); color: var(--color-accent-strong); }
.public-article__type-badge.is-md { background: var(--color-accent-soft); color: var(--color-accent); }
.public-article__type-badge.is-code { background: var(--color-cool-soft); color: var(--color-cool); }
.public-article__type-badge.is-plain { background: var(--color-fill); color: var(--color-text-muted); }
.public-article__header h1 { overflow: hidden; margin: 0; color: var(--color-text-primary); font-size: clamp(1.3rem, 3vw, 1.85rem); line-height: 1.3; overflow-wrap: anywhere; }
.public-article__header time { display: flex; align-items: center; gap: 0.35rem; margin-top: 0.65rem; color: var(--color-text-muted); font-size: 0.72rem; }
.public-article__header time svg { width: 0.8rem; height: 0.8rem; }
.public-article__file-meta { display: flex; flex-wrap: wrap; gap: 0.4rem 0.85rem; margin-top: 0.85rem; color: var(--color-text-muted); font-family: var(--font-mono); font-size: 0.68rem; }
.public-article__meta-name { color: var(--color-text-secondary); font-weight: 600; }
.public-article__download { display: inline-flex; flex: 0 0 auto; min-height: 2.2rem; align-items: center; justify-content: center; gap: 0.38rem; padding: 0 0.95rem; border: 1px solid var(--color-accent); border-radius: var(--radius-sm); background: var(--color-accent); color: var(--color-on-accent); font-size: 0.75rem; font-weight: 700; text-decoration: none; white-space: nowrap; transition: background-color 150ms ease, border-color 150ms ease; }
.public-article__download:hover { border-color: var(--color-accent-strong); background: var(--color-accent-strong); }
.public-article__download svg { width: 0.85rem; height: 0.85rem; }

.public-preview-bar { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.65rem; padding: 0.55rem clamp(1rem, 4vw, 2rem); border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); }
.public-preview-bar__tabs { display: inline-flex; gap: 0.2rem; padding: 0.16rem; border-radius: var(--radius-sm); background: var(--color-fill); }
.public-preview-bar__tabs button { min-height: 1.75rem; padding: 0 0.75rem; border: 0; border-radius: calc(var(--radius-sm) - 0.08rem); background: transparent; color: var(--color-text-muted); cursor: pointer; font: inherit; font-size: 0.72rem; font-weight: 700; }
.public-preview-bar__tabs button.is-active { background: var(--color-surface); color: var(--color-accent); box-shadow: 0 1px 2px rgba(20, 32, 24, 0.08); }
.public-preview-bar__tabs button:focus-visible, .public-xlsx__tabs button:focus-visible, .public-preview-bar__action:focus-visible { outline: 2px solid var(--color-accent-line); outline-offset: 2px; }
.public-preview-bar__hint { color: var(--color-text-muted); font-size: 0.7rem; }
.public-preview-bar__action { display: inline-flex; align-items: center; gap: 0.3rem; color: var(--color-accent); font-size: 0.74rem; font-weight: 700; text-decoration: none; }
.public-preview-bar__action:hover { text-decoration: underline; }
.public-preview-bar__action svg { width: 0.8rem; height: 0.8rem; }
.public-preview-note { margin: 0.85rem 1rem 0; padding: 0.45rem 0.75rem; border-radius: var(--radius-sm); background: var(--color-warning-soft); color: var(--color-warning-ink); font-size: 0.72rem; line-height: 1.5; }
.public-preview-empty { margin: 0; padding: 2.5rem 1rem; color: var(--color-text-muted); font-size: 0.8rem; text-align: center; }

.public-article__pdf { display: block; width: 100%; height: min(80vh, 64rem); border: 0; background: #e9ece9; }
.public-article__body { padding: clamp(1.2rem, 5vw, 3.5rem); color: var(--color-text-secondary); font-size: 0.95rem; line-height: 1.8; }

.public-docx-canvas { padding: clamp(0.8rem, 3vw, 2rem); background: var(--color-preview-canvas); }
.public-docx-canvas__paper { max-width: 54rem; margin: 0 auto; border-radius: var(--radius-sm); background: var(--color-paper); box-shadow: var(--shadow-paper-sheet); }
.public-article__word { padding: clamp(1.4rem, 5vw, 3.8rem); color: var(--color-text-primary); }
.public-article__word :deep(p) { margin: 0.5rem 0; }
.public-article__word :deep(img) { max-width: 100%; height: auto; }
.public-article__word :deep(table) { width: 100%; margin: 1rem 0; border-collapse: collapse; }
.public-article__word :deep(th), .public-article__word :deep(td) { padding: 0.5rem 0.7rem; border: 1px solid var(--color-border-strong); text-align: left; vertical-align: top; }

.public-xlsx { border-top: 1px solid var(--color-border); }
.public-xlsx__bar { display: flex; align-items: center; justify-content: space-between; gap: 0.75rem; padding: 0.55rem 0.85rem 0; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); }
.public-xlsx__tabs { display: flex; min-width: 0; gap: 0.25rem; overflow-x: auto; }
.public-xlsx__tabs button { flex: 0 0 auto; min-height: 2.1rem; padding: 0 0.85rem; border: 1px solid transparent; border-bottom: 0; border-radius: var(--radius-sm) var(--radius-sm) 0 0; background: transparent; color: var(--color-text-muted); cursor: pointer; font: inherit; font-size: 0.74rem; font-weight: 600; }
.public-xlsx__tabs button.is-active { border-color: var(--color-border); background: var(--color-surface); color: var(--color-accent); }
.public-xlsx__tabs button:disabled { cursor: default; opacity: 0.65; }
.public-xlsx__bar .public-preview-bar__hint { flex: 0 0 auto; padding-bottom: 0.5rem; }

.public-article__workbook { overflow: hidden; }
.public-sheet-table-wrap { max-height: 70vh; overflow: auto; border-top: 1px solid var(--color-border); }
.public-article__workbook > .public-preview-note + .public-sheet-table-wrap { margin-top: 0.75rem; border-top: 0; }
.public-sheet-table { width: 100%; border-collapse: separate; border-spacing: 0; color: var(--color-text-secondary); font-size: 0.8rem; }
.public-sheet-table th, .public-sheet-table td { padding: 0.45rem 0.7rem; border-right: 1px solid var(--color-border); border-bottom: 1px solid var(--color-border); text-align: left; }
.public-sheet-table thead th { position: sticky; top: 0; z-index: 2; background: var(--color-surface-inset); color: var(--color-text-primary); font-weight: 700; white-space: nowrap; }
.public-sheet-table .is-row-no { position: sticky; left: 0; z-index: 1; min-width: 2.8rem; background: var(--color-surface-inset); color: var(--color-text-muted); font-size: 0.68rem; font-weight: 600; text-align: center; user-select: none; }
.public-sheet-table thead .is-row-no, .public-sheet-table thead .is-col-label { z-index: 3; }
.public-sheet-table thead .is-col-label, .public-sheet-table th.is-col-label { text-align: center; font-weight: 600; }
.public-sheet-table thead th.is-corner { left: 0; z-index: 4; }
.public-sheet-table .is-corner { position: sticky; left: 0; min-width: 2.8rem; }
.public-sheet-table td { max-width: 24rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.public-sheet-table td.has-formula { position: relative; background-image: linear-gradient(135deg, transparent 50%, var(--color-accent) 50%, var(--color-accent) 65%, transparent 66%); background-size: 6px 6px; background-repeat: no-repeat; background-position: top right; }

.public-article__image-wrap { display: grid; place-items: center; background: var(--color-preview-canvas); }
.public-article__image-wrap img { max-width: 100%; max-height: 74vh; object-fit: contain; border-radius: var(--radius-sm); box-shadow: var(--shadow-paper-sheet); }

.public-binary-state__icon { display: grid; width: 3.2rem; height: 3.2rem; margin-bottom: 0.35rem; place-items: center; border-radius: var(--radius-lg); background: var(--color-accent-soft); color: var(--color-accent); }
.public-binary-state__icon svg { width: 1.5rem; height: 1.5rem; }
.public-binary-state__meta { color: var(--color-text-muted); font-family: var(--font-mono); font-size: 0.72rem; }
.public-binary-state .public-article__download { margin-top: 0.5rem; }

.public-article__body :deep(h1), .public-article__body :deep(h2), .public-article__body :deep(h3), .public-article__body :deep(h4) { margin: 1.6rem 0 0.65rem; color: var(--color-text-primary); line-height: 1.35; }
.public-article__body :deep(h1:first-child), .public-article__body :deep(h2:first-child) { margin-top: 0; }
.public-article__body :deep(h1) { font-size: 1.65rem; }
.public-article__body :deep(h2) { font-size: 1.35rem; }
.public-article__body :deep(h3) { font-size: 1.1rem; }
.public-article__body :deep(p) { margin: 0.65rem 0; }
.public-article__body :deep(ul), .public-article__body :deep(ol) { padding-left: 1.5rem; }
.public-article__body :deep(blockquote) { margin: 1rem 0; padding: 0.5rem 1rem; border-left: 3px solid var(--color-accent); background: var(--color-accent-soft); }
.public-article__body :deep(pre) { overflow-x: auto; padding: 1rem; border-radius: var(--radius-md); background: var(--color-code-bg); color: var(--color-code-text); }
.public-article__body :deep(pre code) { padding: 0; background: transparent; color: inherit; }
.public-article__body :deep(code) { padding: 0.12rem 0.3rem; border-radius: 0.25rem; background: var(--color-fill); font-family: var(--font-mono); font-size: 0.84em; }
.public-article__body :deep(table) { width: 100%; margin: 1rem 0; border-collapse: collapse; }
.public-article__body :deep(th), .public-article__body :deep(td) { padding: 0.55rem 0.7rem; border: 1px solid var(--color-border); text-align: left; }
.public-article__body :deep(th) { background: var(--color-fill-subtle); color: var(--color-text-primary); }
.public-article__body :deep(a) { color: var(--color-accent); text-decoration: underline; }

@keyframes public-share-spin { to { transform: rotate(360deg); } }
@media (max-width: 42rem) {
  .public-share-page__shell { width: min(100% - 1rem, 74rem); }
  .public-article { margin-top: 1.25rem; }
  .public-article__heading { flex-direction: column; gap: 0.85rem; }
}
</style>

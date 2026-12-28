<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from '@/i18n'
import { renderMarkdown } from '@/components/editor/markdown'
import {
  downloadPublicArticleShareRequest,
  getPublicArticleShareRequest,
  type PublicArticleShare,
} from '@/modules/session/public-article-share-api'
import { parseWordPreviewHtml, parseWorkbookPreview, type WorkbookPreviewData } from '@/modules/project-material/utils/material-preview'

const route = useRoute()
const { t } = useI18n()
const article = ref<PublicArticleShare | null>(null)
const loading = ref(false)
const previewLoading = ref(false)
const error = ref('')
const previewError = ref('')
const requestSerial = ref(0)
const token = computed(() => String(route.params.token ?? ''))
const renderedContent = computed(() => article.value?.content ? renderMarkdown(article.value.content) : '')
const isTextPreview = computed(() => article.value?.previewKind === 'TEXT')
const isMarkdownPreview = computed(() => article.value?.previewKind === 'MARKDOWN')
const isPdfPreview = computed(() => article.value?.previewKind === 'PDF')
const isDocxPreview = computed(() => article.value?.previewKind === 'DOCX')
const isXlsxPreview = computed(() => article.value?.previewKind === 'XLSX')
const isImagePreview = computed(() => article.value?.previewKind === 'IMAGE')
const isBinaryPreview = computed(() => article.value?.previewKind === 'BINARY')
const canPreview = computed(() => Boolean(article.value && !isBinaryPreview.value))
const wordHtml = ref('')
const imageUrl = ref('')
const workbook = ref<WorkbookPreviewData | null>(null)
let objectUrl = ''
let disposed = false

const workbookColumns = computed(() => Math.max(1, ...(workbook.value?.activeSheet.rows.map((row) => row.length) ?? [1])))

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
  if (!canPreview.value || isMarkdownPreview.value || isTextPreview.value || isPdfPreview.value) return
  if (!result.downloadUrl) {
    previewError.value = t('publicShare.previewUnavailable')
    return
  }
  previewLoading.value = true
  try {
    const blob = await downloadPublicArticleShareRequest(result.downloadUrl)
    if (disposed || requestId !== requestSerial.value) return
    if (isDocxPreview.value) wordHtml.value = await parseWordPreviewHtml(await blob.arrayBuffer())
    else if (isXlsxPreview.value) workbook.value = await parseWorkbookPreview(await blob.arrayBuffer())
    else if (isImagePreview.value) {
      objectUrl = URL.createObjectURL(blob)
      imageUrl.value = objectUrl
    }
  } catch (previewRequestError) {
    if (requestId === requestSerial.value) previewError.value = previewRequestError instanceof Error ? previewRequestError.message : t('publicShare.previewFailed')
  } finally {
    if (requestId === requestSerial.value) previewLoading.value = false
  }
}

function disposePreview(): void {
  if (objectUrl) URL.revokeObjectURL(objectUrl)
  objectUrl = ''
  imageUrl.value = ''
  wordHtml.value = ''
  workbook.value = null
  previewLoading.value = false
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
            <div>
              <p>{{ t('publicShare.snapshot') }}</p>
              <h1>{{ article.title }}</h1>
              <time :datetime="article.expiresAt">{{ t('publicShare.expiresAt', { date: formatExpiry(article.expiresAt) }) }}</time>
            </div>
            <a v-if="article.downloadUrl" class="public-article__download" data-testid="public-share-download" :href="article.downloadUrl" download>{{ t('publicShare.download') }}</a>
          </div>
          <div class="public-article__file-meta" data-testid="public-share-file-meta">
            <span>{{ article.fileName }}</span><span>{{ formatFileSize(article.fileSize) }}</span><span>{{ article.contentType }}</span>
          </div>
        </header>

        <div v-if="previewLoading" class="public-share-page__preview-state" data-testid="public-share-preview-loading" role="status">{{ t('publicShare.previewLoading') }}</div>
        <div v-else-if="previewError" class="public-share-page__preview-state public-share-page__preview-state--error" data-testid="public-share-preview-error" role="alert">
          <strong>{{ t('publicShare.previewFailed') }}</strong><p>{{ previewError }}</p>
        </div>
        <!-- renderMarkdown 先转义原始 HTML，并只生成安全的 https/mailto 链接。 -->
        <!-- eslint-disable-next-line vue/no-v-html -->
        <div v-else-if="isMarkdownPreview" class="public-article__body markdown-body" data-testid="public-article-content" v-html="renderedContent" />
        <pre v-else-if="isTextPreview" class="public-article__body public-article__text" data-testid="public-text-content">{{ article.content || '' }}</pre>
        <iframe v-else-if="isPdfPreview && article.downloadUrl" class="public-article__pdf" data-testid="public-pdf-preview" :src="article.downloadUrl" :title="article.fileName" />
        <!-- mammoth output is sanitized by the shared material preview utility. -->
        <!-- eslint-disable-next-line vue/no-v-html -->
        <div v-else-if="isDocxPreview && wordHtml" class="public-article__body public-article__word" data-testid="public-docx-preview" v-html="wordHtml" />
        <div v-else-if="isXlsxPreview && workbook" class="public-article__body public-article__workbook" data-testid="public-xlsx-preview">
          <div class="public-article__sheet-name">{{ workbook.activeSheet.name }}</div>
          <table><tbody><tr v-for="(row, rowIndex) in workbook.activeSheet.rows" :key="rowIndex"><td v-for="(_, cellIndex) in workbookColumns" :key="cellIndex">{{ row[cellIndex] || '' }}</td></tr></tbody></table>
        </div>
        <div v-else-if="isImagePreview && imageUrl" class="public-article__body public-article__image-wrap" data-testid="public-image-preview"><img :src="imageUrl" :alt="article.fileName" /></div>
        <div v-else class="public-share-page__preview-state" data-testid="public-binary-preview">
          <strong>{{ t('publicShare.binaryTitle') }}</strong><p>{{ article.fileName }} · {{ t('publicShare.binaryDescription') }}</p>
          <a v-if="article.downloadUrl" class="public-article__download" :href="article.downloadUrl" download>{{ t('publicShare.download') }}</a>
        </div>
      </article>
    </div>
  </main>
</template>

<style lang="scss" scoped>
.public-share-page { min-height: 100vh; background: var(--color-surface-inset); color: var(--color-text-primary); }
.public-share-page__shell { width: min(100% - 2rem, 68rem); margin: 0 auto; padding: 1.2rem 0 4rem; }
.public-share-page__brand { display: flex; align-items: center; gap: 0.5rem; color: var(--color-text-muted); font-size: 0.75rem; font-weight: 800; letter-spacing: 0.04em; }
.public-share-page__mark { display: grid; width: 1.8rem; height: 1.8rem; place-items: center; border-radius: 0.5rem; background: var(--color-accent); color: var(--color-on-accent); font-size: 0.95rem; }
.public-share-page__eyebrow { margin-left: 0.35rem; color: var(--color-accent); font-size: 0.62rem; letter-spacing: 0.12em; }
.public-share-page__state, .public-share-page__preview-state { display: grid; min-height: 50vh; gap: 0.55rem; place-content: center; justify-items: center; color: var(--color-text-muted); text-align: center; }
.public-share-page__state strong, .public-share-page__preview-state strong { color: var(--color-text-primary); font-size: 1rem; }
.public-share-page__state p, .public-share-page__preview-state p { max-width: 30rem; margin: 0; font-size: 0.78rem; line-height: 1.5; }
.public-share-page__state--error, .public-share-page__preview-state--error { color: var(--color-danger); }
.public-share-page__state button { min-height: 2.2rem; padding: 0 0.9rem; border: 1px solid var(--color-accent); border-radius: var(--radius-sm); background: var(--color-accent); color: var(--color-on-accent); cursor: pointer; font: inherit; font-size: 0.75rem; font-weight: 800; }
.public-article { margin-top: 2.4rem; overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-xl); background: var(--color-surface); box-shadow: var(--shadow-panel); }
.public-article__header { padding: clamp(1.4rem, 4vw, 3.2rem) clamp(1.2rem, 6vw, 4.5rem) 1.5rem; border-bottom: 1px solid var(--color-border); }
.public-article__heading { display: flex; align-items: flex-start; justify-content: space-between; gap: 1.5rem; }
.public-article__header p { margin: 0 0 0.75rem; color: var(--color-accent); font-size: 0.62rem; font-weight: 850; letter-spacing: 0.13em; text-transform: uppercase; }
.public-article__header h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.5rem, 4vw, 2.5rem); line-height: 1.25; }
.public-article__header time { display: block; margin-top: 0.8rem; color: var(--color-text-muted); font-size: 0.72rem; }
.public-article__file-meta { display: flex; flex-wrap: wrap; gap: 0.45rem 0.9rem; margin-top: 1rem; color: var(--color-text-muted); font-family: var(--font-mono); font-size: 0.68rem; }
.public-article__download { display: inline-flex; min-height: 2.2rem; align-items: center; padding: 0 0.9rem; border: 1px solid var(--color-accent); border-radius: var(--radius-sm); background: var(--color-accent); color: var(--color-on-accent); font-size: 0.75rem; font-weight: 800; text-decoration: none; white-space: nowrap; }
.public-article__body { padding: clamp(1.2rem, 6vw, 4.5rem); color: var(--color-text-secondary); font-size: 0.95rem; line-height: 1.75; }
.public-article__text { width: 100%; margin: 0; overflow-x: auto; box-sizing: border-box; white-space: pre-wrap; font-family: var(--font-mono); }
.public-article__pdf { display: block; width: 100%; height: min(78vh, 62rem); border: 0; background: #f4f5f7; }
.public-article__word :deep(table), .public-article__workbook table { width: 100%; border-collapse: collapse; }
.public-article__word :deep(th), .public-article__word :deep(td), .public-article__workbook td { padding: 0.55rem 0.7rem; border: 1px solid var(--color-border); text-align: left; }
.public-article__workbook { overflow-x: auto; }
.public-article__sheet-name { margin-bottom: 0.8rem; color: var(--color-text-primary); font-size: 0.8rem; font-weight: 800; }
.public-article__image-wrap { display: grid; place-items: center; }
.public-article__image-wrap img { max-width: 100%; max-height: 72vh; object-fit: contain; }
.public-article__body :deep(h1), .public-article__body :deep(h2), .public-article__body :deep(h3), .public-article__body :deep(h4) { margin: 1.6rem 0 0.65rem; color: var(--color-text-primary); line-height: 1.35; }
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
@media (max-width: 42rem) { .public-share-page__shell { width: min(100% - 1rem, 68rem); } .public-article { margin-top: 1.5rem; } .public-article__heading { display: block; } .public-article__download { margin-top: 1rem; } }
</style>

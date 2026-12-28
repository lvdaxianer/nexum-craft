<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useI18n } from '@/i18n'
import { renderMarkdown } from '@/components/editor/markdown'
import { getPublicArticleShareRequest, type PublicArticleShare } from '@/modules/session/public-article-share-api'

const route = useRoute()
const { t } = useI18n()
const article = ref<PublicArticleShare | null>(null)
const loading = ref(false)
const error = ref('')
const requestSerial = ref(0)
const token = computed(() => String(route.params.token ?? ''))
const renderedContent = computed(() => article.value ? renderMarkdown(article.value.content) : '')

async function loadArticle(): Promise<void> {
  const currentToken = token.value
  const requestId = ++requestSerial.value
  article.value = null
  error.value = ''
  if (!currentToken) {
    error.value = t('publicShare.invalid')
    return
  }
  loading.value = true
  try {
    const result = await getPublicArticleShareRequest(currentToken)
    if (requestId === requestSerial.value && currentToken === token.value) article.value = result
  } catch (requestError) {
    if (requestId === requestSerial.value && currentToken === token.value) {
      error.value = requestError instanceof Error ? requestError.message : t('publicShare.loadFailed')
    }
  } finally {
    if (requestId === requestSerial.value && currentToken === token.value) loading.value = false
  }
}

function formatExpiry(value: string): string {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString()
}

onMounted(() => { void loadArticle() })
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
          <p>{{ t('publicShare.snapshot') }}</p>
          <h1>{{ article.title }}</h1>
          <time :datetime="article.expiresAt">{{ t('publicShare.expiresAt', { date: formatExpiry(article.expiresAt) }) }}</time>
        </header>
        <!-- renderMarkdown 先转义原始 HTML，并只生成安全的 https/mailto 链接。 -->
        <!-- eslint-disable-next-line vue/no-v-html -->
        <div class="public-article__body markdown-body" data-testid="public-article-content" v-html="renderedContent" />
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
.public-share-page__state { display: grid; min-height: 50vh; gap: 0.55rem; place-content: center; justify-items: center; color: var(--color-text-muted); text-align: center; }
.public-share-page__state strong { color: var(--color-text-primary); font-size: 1rem; }
.public-share-page__state p { max-width: 30rem; margin: 0; font-size: 0.78rem; line-height: 1.5; }
.public-share-page__state--error { color: var(--color-danger); }
.public-share-page__state button { min-height: 2.2rem; padding: 0 0.9rem; border: 1px solid var(--color-accent); border-radius: var(--radius-sm); background: var(--color-accent); color: var(--color-on-accent); cursor: pointer; font: inherit; font-size: 0.75rem; font-weight: 800; }
.public-article { margin-top: 2.4rem; overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-xl); background: var(--color-surface); box-shadow: var(--shadow-panel); }
.public-article__header { padding: clamp(1.4rem, 4vw, 3.2rem) clamp(1.2rem, 6vw, 4.5rem) 1.5rem; border-bottom: 1px solid var(--color-border); }
.public-article__header p { margin: 0 0 0.75rem; color: var(--color-accent); font-size: 0.62rem; font-weight: 850; letter-spacing: 0.13em; text-transform: uppercase; }
.public-article__header h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.5rem, 4vw, 2.5rem); line-height: 1.25; }
.public-article__header time { display: block; margin-top: 0.8rem; color: var(--color-text-muted); font-size: 0.72rem; }
.public-article__body { padding: clamp(1.2rem, 6vw, 4.5rem); color: var(--color-text-secondary); font-size: 0.95rem; line-height: 1.75; }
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
@media (max-width: 42rem) { .public-share-page__shell { width: min(100% - 1rem, 68rem); } .public-article { margin-top: 1.5rem; } }
</style>

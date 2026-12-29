<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Clock, CopyDocument, Document, Link, Refresh, TopRight } from '@element-plus/icons-vue'
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import { useI18n } from '@/i18n'
import { notifyError } from '@/utils/notify'
import { useArticleShareStore } from '../stores/article-share.store'
import type { ArticleShareRecord, ArticleShareScope } from '../article-share-api'

const props = defineProps<{ scope: ArticleShareScope }>()
const emit = defineEmits<{ close: [] }>()
const { t } = useI18n()
const store = useArticleShareStore()
const copyError = ref('')
const copyingId = ref<string | null>(null)

const scopeKey = computed(() => `${props.scope.type}:${props.scope.id}`)
const scopeLabel = computed(() => props.scope.type === 'quick' ? t('share.quickScope') : t('share.workspaceScope'))
const hasPreviousPage = computed(() => store.page > 1)
const hasVisibleItems = computed(() => store.items.length > 0)

async function loadCurrentScope(page = 1): Promise<void> {
  copyError.value = ''
  await store.load(props.scope, page)
}

async function copyShare(record: ArticleShareRecord): Promise<void> {
  if (record.status !== 'ACTIVE' || copyingId.value) return
  copyingId.value = record.id
  copyError.value = ''
  try {
    if (navigator.clipboard?.writeText) {
      await navigator.clipboard.writeText(record.publicUrl)
    } else {
      const textarea = document.createElement('textarea')
      textarea.value = record.publicUrl
      textarea.setAttribute('readonly', '')
      textarea.style.position = 'fixed'
      textarea.style.opacity = '0'
      document.body.appendChild(textarea)
      textarea.select()
      const copied = document.execCommand?.('copy') ?? false
      textarea.remove()
      if (!copied) throw new Error(t('share.copyFailed'))
    }
    ElMessage.success(t('share.copied'))
  } catch (error) {
    copyError.value = error instanceof Error ? error.message : t('share.copyFailed')
    notifyError(copyError.value)
  } finally {
    copyingId.value = null
  }
}

async function revokeShare(record: ArticleShareRecord): Promise<void> {
  if (record.status !== 'ACTIVE' || store.pendingRevokeId) return
  try {
    await ElMessageBox.confirm(
      t('share.revokeDesc', { title: record.title }),
      t('share.revokeTitle'),
      { type: 'warning', confirmButtonText: t('share.revokeConfirm'), cancelButtonText: t('common.cancel') },
    )
  } catch {
    return
  }
  const revoked = await store.revoke(props.scope, record.id)
  if (revoked) ElMessage.success(t('share.revoked'))
  else if (store.error) notifyError(store.error)
}

function statusLabel(status: string): string {
  if (status === 'ACTIVE') return t('share.active')
  if (status === 'REVOKED') return t('share.revokedStatus')
  if (status === 'EXPIRED') return t('share.expiredStatus')
  return status
}

function formatDate(value: string): string {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString()
}

onMounted(() => { void store.open(props.scope) })
watch(scopeKey, () => { void store.open(props.scope) })
</script>

<template>
  <AppDrawer
    :title="t('share.title')"
    :eyebrow="scopeLabel"
    width="32rem"
    :z-index="3400"
    :aria-label="t('share.drawerAria')"
    data-testid="session-share-drawer"
    @close="emit('close')"
  >
    <template #title>
      <div class="share-drawer__title-row">
        <h2>{{ t('share.title') }}</h2>
        <span v-if="store.total > 0" class="share-drawer__count" data-testid="share-total-count">
          {{ t('share.totalCount', { total: store.total }) }}
        </span>
      </div>
    </template>

    <template #subheader>
      <div class="share-drawer__subheader">
        <p class="share-drawer__hint">{{ t('share.hint') }}</p>
        <button
          type="button"
          class="share-drawer__refresh"
          :disabled="store.loading"
          :title="t('share.refresh')"
          :aria-label="t('share.refresh')"
          data-testid="share-refresh"
          @click="loadCurrentScope(store.page)"
        >
          <Refresh aria-hidden="true" />
        </button>
      </div>
    </template>

    <div v-if="store.loading && !hasVisibleItems" class="share-drawer__state" data-testid="share-loading" role="status" aria-live="polite">
      <span class="share-drawer__spinner" aria-hidden="true"></span>
      {{ t('share.loading') }}
    </div>
    <div v-else-if="store.error && !hasVisibleItems" class="share-drawer__state share-drawer__state--error" data-testid="share-error" role="alert">
      <strong>{{ store.error }}</strong>
      <button type="button" data-testid="share-retry" @click="loadCurrentScope()">{{ t('share.retry') }}</button>
    </div>
    <div v-else-if="!hasVisibleItems" class="share-drawer__state" data-testid="share-empty">
      <span class="share-drawer__empty-icon" aria-hidden="true"><Link /></span>
      <strong>{{ t('share.empty') }}</strong>
      <p>{{ t('share.emptyHint') }}</p>
    </div>
    <template v-else>
      <div v-if="store.loading" class="share-drawer__refreshing" data-testid="share-refreshing" role="status" aria-live="polite">
        <span class="share-drawer__spinner share-drawer__spinner--small" aria-hidden="true"></span>
        {{ t('share.loading') }}
      </div>
      <div v-if="store.error" class="share-drawer__inline-error" data-testid="share-inline-error" role="alert">
        <span>{{ store.error }}</span>
        <button type="button" data-testid="share-inline-retry" @click="loadCurrentScope(store.page)">{{ t('share.retry') }}</button>
      </div>
      <ul class="share-list" aria-label="共享地址列表">
        <li
          v-for="share in store.items"
          :key="share.id"
          class="share-list__item"
          :class="{ 'is-inactive': share.status !== 'ACTIVE' }"
          :data-testid="`share-row-${share.id}`"
        >
          <div class="share-list__heading">
            <span class="share-list__file-icon" aria-hidden="true"><Document /></span>
            <div class="share-list__title-block">
              <strong :title="share.title">{{ share.title }}</strong>
              <code class="share-list__path" :title="share.sourcePath">{{ share.sourcePath }}</code>
            </div>
            <span class="share-list__status" :class="`is-${share.status.toLowerCase()}`">
              <i class="share-list__status-dot" aria-hidden="true"></i>
              {{ statusLabel(share.status) }}
            </span>
          </div>

          <div class="share-list__url-row" :title="share.publicUrl">
            <Link class="share-list__url-icon" aria-hidden="true" />
            <span class="share-list__url">{{ share.publicUrl }}</span>
            <button
              v-if="share.status === 'ACTIVE'"
              type="button"
              class="share-list__url-copy"
              :aria-label="t('share.copy')"
              :title="t('share.copy')"
              :data-testid="`share-url-copy-${share.id}`"
              @click="copyShare(share)"
            >
              <CopyDocument aria-hidden="true" />
            </button>
          </div>

          <p class="share-list__expires">
            <Clock aria-hidden="true" />
            <span v-if="share.status === 'REVOKED' && share.revokedAt">{{ t('share.revokedAt', { date: formatDate(share.revokedAt) }) }}</span>
            <span v-else>{{ t('share.expiresAt', { date: formatDate(share.expiresAt) }) }}</span>
          </p>

          <div class="share-list__actions">
            <a
              v-if="share.status === 'ACTIVE'"
              class="is-primary"
              :href="share.publicUrl"
              target="_blank"
              rel="noopener noreferrer"
              :data-testid="`share-preview-${share.id}`"
            >
              <span>{{ t('share.preview') }}</span>
              <TopRight aria-hidden="true" />
            </a>
            <button
              type="button"
              class="is-secondary"
              :disabled="share.status !== 'ACTIVE' || Boolean(copyingId)"
              :data-testid="`share-copy-${share.id}`"
              @click="copyShare(share)"
            >
              <CopyDocument aria-hidden="true" />
              <span>{{ copyingId === share.id ? t('share.copying') : t('share.copy') }}</span>
            </button>
            <button
              v-if="share.status === 'ACTIVE'"
              type="button"
              class="is-danger"
              :disabled="Boolean(store.pendingRevokeId)"
              :data-testid="`share-revoke-${share.id}`"
              @click="revokeShare(share)"
            >
              {{ store.pendingRevokeId === share.id ? t('share.revoking') : t('share.revoke') }}
            </button>
          </div>
        </li>
      </ul>
      <nav v-if="store.totalPages > 1" class="share-pagination" :aria-label="t('share.paginationAria')">
        <button type="button" :disabled="!hasPreviousPage || store.loading" @click="loadCurrentScope(store.page - 1)">{{ t('share.previous') }}</button>
        <span>{{ t('share.page', { page: store.page, totalPages: store.totalPages }) }}</span>
        <button type="button" :disabled="!store.hasNext || store.loading" @click="loadCurrentScope(store.page + 1)">{{ t('share.next') }}</button>
      </nav>
    </template>

    <p v-if="copyError" class="share-drawer__copy-error" role="alert">{{ copyError }}</p>
  </AppDrawer>
</template>

<style lang="scss" scoped>
.share-drawer__title-row { display: flex; flex-wrap: wrap; align-items: center; gap: 0.6rem; }
.share-drawer__title-row h2 { margin: 0; color: var(--color-text-primary); font-size: 1.08rem; font-weight: 750; }
.share-drawer__count { padding: 0.2rem 0.55rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.68rem; font-weight: 700; line-height: 1.3; }
.share-drawer__subheader { display: flex; align-items: flex-start; justify-content: space-between; gap: 0.75rem; }
.share-drawer__hint { flex: 1; min-width: 0; margin: 0; color: var(--color-text-muted); font-size: 0.75rem; line-height: 1.6; }
.share-drawer__refresh { display: grid; width: 1.85rem; height: 1.85rem; flex: 0 0 auto; place-items: center; padding: 0; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-text-muted); cursor: pointer; transition: border-color 150ms ease, color 150ms ease, background-color 150ms ease; }
.share-drawer__refresh svg { width: 0.85rem; height: 0.85rem; }
.share-drawer__refresh:not(:disabled):hover { border-color: var(--color-accent-line); background: var(--color-accent-soft); color: var(--color-accent); }
.share-drawer__refresh:disabled { cursor: default; opacity: 0.55; }
.share-drawer__refresh:focus-visible, .share-list button:focus-visible, .share-list a:focus-visible, .share-pagination button:focus-visible { outline: 2px solid var(--color-accent-line); outline-offset: 2px; }

.share-drawer__state { display: grid; min-height: 16rem; gap: 0.6rem; place-content: center; justify-items: center; padding: 1.5rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); background: var(--color-surface-inset); color: var(--color-text-muted); text-align: center; }
.share-drawer__state strong { color: var(--color-text-primary); font-size: 0.88rem; }
.share-drawer__state p { max-width: 21rem; margin: 0; font-size: 0.75rem; line-height: 1.6; }
.share-drawer__state--error { border-color: var(--color-danger-line); background: var(--color-danger-soft); color: var(--color-danger); }
.share-drawer__state button { min-height: 2rem; margin-top: 0.2rem; padding: 0 0.85rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-accent); cursor: pointer; font: inherit; font-size: 0.75rem; font-weight: 700; }
.share-drawer__spinner { width: 1.4rem; height: 1.4rem; border: 2px solid var(--color-border); border-top-color: var(--color-accent); border-radius: 50%; animation: share-spin 700ms linear infinite; }
.share-drawer__spinner--small { width: 0.8rem; height: 0.8rem; border-width: 1px; }
.share-drawer__refreshing { display: flex; align-items: center; gap: 0.4rem; color: var(--color-text-muted); font-size: 0.72rem; }
.share-drawer__inline-error { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; padding: 0.5rem 0.7rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.74rem; }
.share-drawer__inline-error button { border: 0; background: transparent; color: var(--color-danger); cursor: pointer; font: inherit; font-weight: 700; text-decoration: underline; }
.share-drawer__empty-icon { display: grid; width: 2.75rem; height: 2.75rem; margin-bottom: 0.15rem; place-items: center; border-radius: 50%; background: var(--color-accent-soft); color: var(--color-accent); }
.share-drawer__empty-icon svg { width: 1.2rem; height: 1.2rem; }

.share-list { display: grid; gap: 0.8rem; margin: 0; padding: 0; list-style: none; }
.share-list__item { display: grid; gap: 0.6rem; padding: 0.95rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); box-shadow: 0 1px 2px rgba(20, 32, 24, 0.03); transition: border-color 160ms ease, box-shadow 160ms ease; }
.share-list__item:not(.is-inactive):hover { border-color: var(--color-accent-line); box-shadow: var(--shadow-panel); }
.share-list__item.is-inactive { border-color: var(--color-border); background: var(--color-surface-inset); }

.share-list__heading { display: flex; min-width: 0; align-items: flex-start; gap: 0.65rem; }
.share-list__file-icon { display: grid; width: 2rem; height: 2rem; flex: 0 0 auto; place-items: center; border-radius: var(--radius-md); background: var(--color-accent-soft); color: var(--color-accent); }
.share-list__file-icon svg { width: 1rem; height: 1rem; }
.is-inactive .share-list__file-icon { background: var(--color-fill); color: var(--color-text-muted); }
.share-list__title-block { display: grid; flex: 1; min-width: 0; gap: 0.22rem; padding-top: 0.05rem; }
.share-list__title-block strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.86rem; font-weight: 700; line-height: 1.35; text-overflow: ellipsis; white-space: nowrap; }
.is-inactive .share-list__title-block strong { color: var(--color-text-secondary); }
.share-list__path { overflow: hidden; color: var(--color-text-muted); font-family: var(--font-mono); font-size: 0.7rem; line-height: 1.3; text-overflow: ellipsis; white-space: nowrap; }

.share-list__status { display: inline-flex; flex: 0 0 auto; align-items: center; gap: 0.32rem; margin-top: 0.05rem; padding: 0.22rem 0.52rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-size: 0.68rem; font-weight: 700; line-height: 1.2; }
.share-list__status-dot { width: 5px; height: 5px; border-radius: 50%; background: currentColor; }
.share-list__status.is-active { background: var(--color-accent-soft); color: var(--color-accent); }
.share-list__status.is-expired { background: var(--color-warning-soft); color: var(--color-warning-ink); }
.share-list__status.is-revoked { background: var(--color-fill); color: var(--color-text-muted); }

.share-list__url-row { display: flex; min-width: 0; align-items: center; gap: 0.45rem; padding: 0.36rem 0.4rem 0.36rem 0.6rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface-inset); }
.is-inactive .share-list__url-row { background: var(--color-fill-subtle); }
.share-list__url-icon { width: 0.8rem; height: 0.8rem; flex: 0 0 auto; color: var(--color-text-muted); }
.share-list__url { flex: 1; min-width: 0; overflow: hidden; color: var(--color-text-secondary); font-family: var(--font-mono); font-size: 0.72rem; line-height: 1.4; text-overflow: ellipsis; white-space: nowrap; user-select: all; }
.is-inactive .share-list__url { color: var(--color-text-muted); }
.share-list__url-copy { display: grid; width: 1.55rem; height: 1.55rem; flex: 0 0 auto; place-items: center; padding: 0; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; transition: background-color 150ms ease, color 150ms ease; }
.share-list__url-copy svg { width: 0.82rem; height: 0.82rem; }
.share-list__url-copy:hover { background: var(--color-accent-soft); color: var(--color-accent); }

.share-list__expires { display: flex; align-items: center; gap: 0.35rem; margin: 0; color: var(--color-text-muted); font-size: 0.72rem; line-height: 1.4; }
.share-list__expires svg { width: 0.8rem; height: 0.8rem; flex: 0 0 auto; }

.share-list__actions { display: flex; flex-wrap: wrap; align-items: center; gap: 0.5rem; margin-top: 0.1rem; padding-top: 0.7rem; border-top: 1px solid var(--color-border); }
.share-list__actions button, .share-list__actions a { display: inline-flex; min-height: 2rem; align-items: center; justify-content: center; gap: 0.32rem; padding: 0 0.78rem; border: 1px solid transparent; border-radius: var(--radius-sm); cursor: pointer; font: inherit; font-size: 0.75rem; font-weight: 700; line-height: 1; text-decoration: none; transition: background-color 150ms ease, border-color 150ms ease, color 150ms ease; }
.share-list__actions svg { width: 0.84rem; height: 0.84rem; }
.share-list__actions .is-primary { background: var(--color-accent); color: var(--color-on-accent); }
.share-list__actions .is-primary:hover { background: var(--color-accent-strong); }
.share-list__actions .is-secondary { border-color: var(--color-border-strong); background: var(--color-surface); color: var(--color-text-primary); }
.share-list__actions .is-secondary:not(:disabled):hover { border-color: var(--color-accent-line); background: var(--color-accent-soft); color: var(--color-accent); }
.share-list__actions .is-danger { margin-left: auto; padding: 0 0.6rem; background: transparent; color: var(--color-text-muted); font-weight: 600; }
.share-list__actions .is-danger:not(:disabled):hover { background: var(--color-danger-soft); color: var(--color-danger); }
.share-list__actions button:disabled { cursor: not-allowed; opacity: 0.45; }

.share-pagination { position: sticky; bottom: -1.1rem; display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; margin: auto 0 -1.1rem; padding: 0.7rem 0 1.1rem; border-top: 1px solid var(--color-border); background: var(--color-surface); color: var(--color-text-muted); font-size: 0.74rem; }
.share-pagination button { padding: 0.35rem 0.65rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-accent); cursor: pointer; font: inherit; font-weight: 700; }
.share-pagination button:not(:disabled):hover { border-color: var(--color-accent-line); background: var(--color-accent-soft); }
.share-pagination button:disabled { cursor: default; opacity: 0.45; }
.share-drawer__copy-error { margin: auto 0 0; padding: 0.5rem 0.7rem; border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.74rem; line-height: 1.5; }

@keyframes share-spin { to { transform: rotate(360deg); } }
</style>

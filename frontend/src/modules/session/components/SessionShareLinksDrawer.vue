<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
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
    width="30rem"
    :z-index="3400"
    :aria-label="t('share.drawerAria')"
    data-testid="session-share-drawer"
    @close="emit('close')"
  >
    <template #subheader>
      <p class="share-drawer__hint">{{ t('share.hint') }}</p>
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
      <span class="share-drawer__empty-icon" aria-hidden="true">⌁</span>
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
        <li v-for="share in store.items" :key="share.id" class="share-list__item" :data-testid="`share-row-${share.id}`">
          <div class="share-list__heading">
            <strong>{{ share.title }}</strong>
            <span class="share-list__status" :class="`is-${share.status.toLowerCase()}`">{{ share.status === 'ACTIVE' ? t('share.active') : share.status }}</span>
          </div>
          <code class="share-list__path">{{ share.sourcePath }}</code>
          <p class="share-list__expires">{{ t('share.expiresAt', { date: formatDate(share.expiresAt) }) }}</p>
          <div class="share-list__actions">
            <a v-if="share.status === 'ACTIVE'" :href="share.publicUrl" target="_blank" rel="noopener noreferrer" :data-testid="`share-preview-${share.id}`">
              {{ t('share.preview') }}
            </a>
            <button type="button" :disabled="share.status !== 'ACTIVE' || copyingId === share.id" :data-testid="`share-copy-${share.id}`" @click="copyShare(share)">
              {{ copyingId === share.id ? t('share.copying') : t('share.copy') }}
            </button>
            <button type="button" class="is-danger" :disabled="share.status !== 'ACTIVE' || Boolean(store.pendingRevokeId)" :data-testid="`share-revoke-${share.id}`" @click="revokeShare(share)">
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
.share-drawer__hint { margin: 0; color: var(--color-text-muted); font-size: 0.74rem; line-height: 1.5; }
.share-drawer__state { display: grid; min-height: 14rem; gap: 0.55rem; place-content: center; justify-items: center; color: var(--color-text-muted); text-align: center; }
.share-drawer__state strong { color: var(--color-text-primary); font-size: 0.82rem; }
.share-drawer__state p { max-width: 20rem; margin: 0; font-size: 0.72rem; line-height: 1.5; }
.share-drawer__state--error { color: var(--color-danger); }
.share-drawer__state button { min-height: 2rem; padding: 0 0.8rem; border: 1px solid var(--color-accent); border-radius: var(--radius-sm); background: transparent; color: var(--color-accent); cursor: pointer; font: inherit; font-size: 0.72rem; font-weight: 800; }
.share-drawer__spinner { width: 1.4rem; height: 1.4rem; border: 2px solid var(--color-border); border-top-color: var(--color-accent); border-radius: 50%; animation: share-spin 700ms linear infinite; }
.share-drawer__spinner--small { width: 0.8rem; height: 0.8rem; border-width: 1px; }
.share-drawer__refreshing { display: flex; align-items: center; gap: 0.4rem; margin-bottom: 0.6rem; color: var(--color-text-muted); font-size: 0.68rem; }
.share-drawer__inline-error { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; margin-bottom: 0.6rem; color: var(--color-danger); font-size: 0.68rem; }
.share-drawer__inline-error button { border: 0; background: transparent; color: var(--color-accent); cursor: pointer; font: inherit; font-weight: 800; }
.share-drawer__empty-icon { display: grid; width: 2.3rem; height: 2.3rem; place-items: center; border-radius: 50%; background: var(--color-accent-soft); color: var(--color-accent); font-size: 1.2rem; }
.share-list { display: grid; gap: 0.65rem; margin: 0; padding: 0; list-style: none; }
.share-list__item { display: grid; gap: 0.45rem; padding: 0.8rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.share-list__heading { display: flex; min-width: 0; align-items: center; justify-content: space-between; gap: 0.6rem; }
.share-list__heading strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.8rem; text-overflow: ellipsis; white-space: nowrap; }
.share-list__status { flex: 0 0 auto; color: var(--color-text-muted); font-size: 0.65rem; font-weight: 800; }
.share-list__status.is-active { color: var(--color-accent); }
.share-list__status.is-revoked, .share-list__status.is-expired { color: var(--color-danger); }
.share-list__path { overflow: hidden; color: var(--color-text-secondary); font-family: var(--font-mono); font-size: 0.68rem; text-overflow: ellipsis; white-space: nowrap; }
.share-list__expires { margin: 0; color: var(--color-text-muted); font-size: 0.68rem; }
.share-list__actions { display: flex; gap: 0.45rem; padding-top: 0.15rem; }
.share-list__actions button, .share-list__actions a { display: inline-flex; min-height: 2rem; align-items: center; padding: 0 0.7rem; border: 1px solid var(--color-accent-line); border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-accent); cursor: pointer; font: inherit; font-size: 0.7rem; font-weight: 800; text-decoration: none; }
.share-list__actions button.is-danger { border-color: color-mix(in srgb, var(--color-danger) 35%, var(--color-border)); color: var(--color-danger); }
.share-list__actions button:disabled { cursor: default; opacity: 0.5; }
.share-pagination { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; margin-top: auto; padding-top: 0.65rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.7rem; }
.share-pagination button { border: 0; background: transparent; color: var(--color-accent); cursor: pointer; font: inherit; font-weight: 800; }
.share-pagination button:disabled { cursor: default; opacity: 0.45; }
.share-drawer__copy-error { margin: auto 0 0; color: var(--color-danger); font-size: 0.72rem; line-height: 1.4; }
@keyframes share-spin { to { transform: rotate(360deg); } }
</style>

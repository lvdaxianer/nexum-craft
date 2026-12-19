<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { ElButton, ElDrawer, ElEmpty, ElMessage, ElPagination, ElTag } from 'element-plus'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { renderMarkdown } from '@/components/editor/markdown'
import { usePromptStore } from '../stores/prompt.store'
import { notifyError } from '@/utils/notify'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = defineProps<{ open: boolean; promptId: string | null }>()
const emit = defineEmits<{ close: [] }>()
const store = usePromptStore()
const view = shallowRef<'list' | 'detail'>('list')
const selectedVersion = shallowRef<number | null>(null)
const versionState = computed(() => props.promptId ? store.versionStates[props.promptId] : undefined)
const prompt = computed(() => props.promptId ? store.findPrompt(props.promptId) : undefined)
const detailBusy = computed(() => Boolean(versionState.value?.detailLoading))
const previewHtml = computed(() => versionState.value?.detail ? renderMarkdown(versionState.value.detail.content) : '')
const detailLength = computed(() => versionState.value?.detail?.content.length ?? 0)

watch(() => [props.open, props.promptId] as const, ([open, id]) => {
  if (!open || !id) return
  view.value = 'list'
  selectedVersion.value = null
  void store.loadPromptVersions(id)
}, { immediate: true })

function close(): void {
  if (detailBusy.value) return
  view.value = 'list'
  selectedVersion.value = null
  emit('close')
}

async function openDetail(version: number): Promise<void> {
  if (!props.promptId || detailBusy.value) return
  selectedVersion.value = version
  view.value = 'detail'
  await store.loadPromptVersion(props.promptId, version)
}

function backToList(): void {
  if (!detailBusy.value) view.value = 'list'
}

function retryList(): void {
  if (props.promptId) void store.loadPromptVersions(props.promptId)
}

function retryDetail(): void {
  if (props.promptId && selectedVersion.value != null) void store.loadPromptVersion(props.promptId, selectedVersion.value)
}

function changePage(page: number): void {
  if (props.promptId && !versionState.value?.loading) void store.loadPromptVersions(props.promptId, { page })
}

async function copyMarkdown(): Promise<void> {
  const content = versionState.value?.detail?.content
  if (!content) return
  try {
    await navigator.clipboard.writeText(content)
    ElMessage.success(t('mk.copied'))
  } catch {
    notifyError(t('mk.copyFailed'))
  }
}

function formatVersionDate(value: string): string {
  return new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}
</script>

<template>
  <ElDrawer
    data-testid="prompt-version-history-drawer"
    class="prompt-version-drawer"
    :model-value="open"
    size="min(100%, 40rem)"
    :show-close="false"
    :close-on-press-escape="!detailBusy"
    @close="close"
  >
    <template #header>
      <div class="version-drawer__heading">
        <div>
          <span class="resource-kicker">PROMPT VERSION HISTORY</span>
          <h3>{{ view === 'list' ? t('mk.versionHistory') : t('mk.versionDetailTitle') }}</h3>
        </div>
        <div class="version-drawer__heading-side">
          <span v-if="versionState && view === 'list'" class="version-drawer__count">{{ t('mk.versionCount', { count: versionState.total }) }}</span>
          <ElButton text :aria-label="t('mk.closeVersionHistory')" :disabled="detailBusy" @click="close">×</ElButton>
        </div>
      </div>
    </template>

    <div v-if="prompt" class="version-drawer__target">
      <span class="version-drawer__target-icon" aria-hidden="true">✧</span>
      <div class="version-drawer__target-info">
        <span class="version-drawer__target-label">{{ t('mk.currentViewing') }}</span>
        <strong :title="prompt.name">{{ prompt.name }}</strong>
      </div>
      <span class="version-drawer__target-version">{{ t('mk.currentV', { version: prompt.version }) }}</span>
    </div>

    <template v-if="view === 'list'">
      <p v-if="versionState?.error" class="state-error" role="alert">{{ versionState.error }} <ElButton text @click="retryList">{{ t('common.retry') }}</ElButton></p>
      <ListSkeleton v-else-if="versionState?.loading && !versionState.items.length" variant="row" :count="3" />
      <ListEmpty v-else-if="!versionState?.items.length" :title="t('mk.versionEmpty')" :description="t('mk.versionEmptyDesc')" />
      <template v-else>
        <div class="version-list" :aria-label="t('mk.versionListAria')" :aria-busy="versionState?.loading">
          <button
            v-for="item in versionState.items"
            :key="item.id"
            type="button"
            class="version-row"
            :class="{ 'version-row--current': item.current }"
            :data-testid="`prompt-version-row-v${item.version}`"
            :disabled="detailBusy"
            @click="openDetail(item.version)"
          >
            <span class="version-row__badge"><strong>v{{ item.version }}</strong></span>
            <span class="version-row__body">
              <span class="version-row__title">
                <strong>{{ item.current ? t('mk.currentEffective') : t('mk.historySnapshot') }}</strong>
                <ElTag v-if="item.current" size="small" type="success" effect="light">{{ t('mk.currentVersionBadge') }}</ElTag>
              </span>
              <span class="version-row__time">{{ t('mk.createdAt', { at: formatVersionDate(item.createdAt) }) }}</span>
            </span>
            <span class="version-row__action">{{ t('mk.viewDetail') }}<span class="version-row__arrow" aria-hidden="true">›</span></span>
          </button>
        </div>
        <div v-if="versionState.total > versionState.pageSize" class="version-pagination">
          <ElPagination
            data-testid="prompt-version-pagination"
            size="small"
            background
            layout="prev, pager, next"
            :current-page="versionState.page"
            :page-size="versionState.pageSize"
            :total="versionState.total"
            :disabled="versionState.loading"
            @current-change="changePage"
          />
        </div>
      </template>
    </template>

    <template v-else>
      <div class="version-detail__nav">
        <ElButton text data-testid="prompt-version-back" :disabled="detailBusy" @click="backToList">{{ t('mk.backToVersionList') }}</ElButton>
        <span class="version-detail__readonly">{{ t('mk.readonlySnapshot') }}</span>
      </div>
      <p v-if="versionState?.detailError" class="state-error" role="alert">{{ versionState.detailError }} <ElButton text @click="retryDetail">{{ t('common.retry') }}</ElButton></p>
      <ListSkeleton v-else-if="detailBusy" variant="row" :count="3" />
      <div v-else-if="versionState?.detail" data-testid="prompt-version-detail" class="version-detail">
        <div class="version-detail__heading">
          <div>
            <span class="resource-kicker">PROMPT SNAPSHOT</span>
            <div class="version-detail__title-row">
              <h4>v{{ versionState.detail.version }}</h4>
              <ElTag v-if="versionState.detail.current" size="small" type="success" effect="light">{{ t('mk.currentVersion') }}</ElTag>
            </div>
          </div>
          <span class="version-detail__chars">{{ t('mk.chars', { count: detailLength }) }}</span>
        </div>
        <p class="version-detail__meta">{{ t('mk.createdAt', { at: formatVersionDate(versionState.detail.createdAt) }) }}</p>
        <div class="version-detail__document">
          <div class="version-detail__doc-bar">
            <span>{{ t('mk.contentMarkdown') }}</span>
            <ElButton size="small" plain data-testid="prompt-version-copy" @click="copyMarkdown">{{ t('mk.copyMarkdown') }}</ElButton>
          </div>
          <!-- eslint-disable-next-line vue/no-v-html -->
          <div class="markdown-body" v-html="previewHtml" />
        </div>
      </div>
      <ElEmpty v-else :description="t('mk.noVersionDetail')" />
    </template>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.prompt-version-drawer :deep(.el-drawer) { border-left: 1px solid var(--color-border-strong); background: var(--color-surface); box-shadow: var(--shadow-xl); }
.prompt-version-drawer :deep(.el-drawer__header) { margin: 0; padding: 1.15rem 1.35rem .9rem; border-bottom: 1px solid var(--color-border); color: inherit; }
.prompt-version-drawer :deep(.el-drawer__body) { padding: 1.1rem 1.35rem 1.35rem; }
.version-drawer__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; width: 100%; }
.version-drawer__heading h3 { margin: .35rem 0 0; color: var(--color-text-primary); font-size: 1.15rem; }
.version-drawer__heading-side { display: flex; align-items: center; gap: .7rem; }
.version-drawer__heading-side :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.version-drawer__count { padding: .2rem .55rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-secondary); font-size: .68rem; white-space: nowrap; }
.resource-kicker { color: var(--color-accent); font-size: .65rem; font-weight: 800; letter-spacing: .12em; }

.version-drawer__target { display: flex; align-items: center; gap: .7rem; margin-bottom: 1.1rem; padding: .75rem .85rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.version-drawer__target-icon { display: grid; width: 2.1rem; height: 2.1rem; flex-shrink: 0; place-items: center; border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 1rem; }
.version-drawer__target-info { display: grid; min-width: 0; flex: 1; gap: .15rem; }
.version-drawer__target-label { color: var(--color-text-muted); font-size: .58rem; font-weight: 700; letter-spacing: .08em; }
.version-drawer__target-info strong { overflow: hidden; color: var(--color-text-primary); font-size: .88rem; text-overflow: ellipsis; white-space: nowrap; }
.version-drawer__target-version { flex-shrink: 0; padding: .25rem .55rem; border-radius: var(--radius-pill); background: var(--color-accent-soft); color: var(--color-accent); font-size: .68rem; font-weight: 700; }

.version-list { display: grid; gap: .65rem; }
.version-row { display: grid; grid-template-columns: auto minmax(0, 1fr) auto; align-items: center; gap: .85rem; width: 100%; min-height: 4.5rem; padding: .8rem .9rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); color: inherit; font: inherit; text-align: left; cursor: pointer; transition: border-color 160ms ease, box-shadow 160ms ease, background 160ms ease; }
.version-row:hover:not(:disabled), .version-row:focus-visible:not(:disabled) { border-color: var(--color-accent-line); background: var(--color-surface); box-shadow: var(--shadow-panel); }
.version-row:disabled { cursor: not-allowed; opacity: .65; }
.version-row--current { border-color: var(--color-accent-line); background: linear-gradient(100deg, var(--color-accent-soft), transparent 55%), var(--color-surface); }
.version-row__badge { display: grid; width: 2.9rem; height: 2.9rem; place-items: center; border-radius: var(--radius-md); background: var(--color-fill); color: var(--color-text-secondary); }
.version-row__badge strong { font-size: .95rem; letter-spacing: -.02em; }
.version-row--current .version-row__badge { background: var(--color-accent-soft-strong); color: var(--color-accent); }
.version-row__body { display: grid; min-width: 0; gap: .3rem; }
.version-row__title { display: flex; align-items: center; gap: .45rem; color: var(--color-text-primary); font-size: .82rem; }
.version-row__time { overflow: hidden; color: var(--color-text-muted); font-size: .7rem; text-overflow: ellipsis; white-space: nowrap; }
.version-row__action { display: inline-flex; align-items: center; gap: .2rem; color: var(--color-text-muted); font-size: .7rem; white-space: nowrap; transition: color 160ms ease; }
.version-row__arrow { color: var(--color-accent); font-size: 1.25rem; line-height: 1; }
.version-row:hover:not(:disabled) .version-row__action { color: var(--color-accent); }
.version-pagination { display: flex; justify-content: center; padding-top: .9rem; }

.version-detail__nav { display: flex; align-items: center; justify-content: space-between; margin-bottom: .85rem; }
.version-detail__nav :deep(.el-button) { padding-left: 0; color: var(--color-text-secondary); font-size: .76rem; }
.version-detail__readonly { color: var(--color-text-muted); font-size: .68rem; }
.version-detail { display: grid; gap: .55rem; }
.version-detail__heading { display: flex; align-items: end; justify-content: space-between; gap: .8rem; }
.version-detail__title-row { display: flex; align-items: center; gap: .55rem; margin-top: .25rem; }
.version-detail__heading h4 { margin: 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -.03em; }
.version-detail__chars { padding: .2rem .55rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-secondary); font-size: .66rem; }
.version-detail__meta { margin: 0 0 .35rem; color: var(--color-text-muted); font-size: .72rem; }
.version-detail__document { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.version-detail__doc-bar { display: flex; align-items: center; justify-content: space-between; gap: .5rem; padding: .5rem .85rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); color: var(--color-text-secondary); font-size: .7rem; font-weight: 700; }
.version-detail__doc-bar :deep(.el-button) { font-size: .68rem; }
.markdown-body { min-height: 16rem; max-height: calc(100vh - 19rem); overflow: auto; padding: 1rem 1.1rem; font-size: .82rem; line-height: 1.75; }
.markdown-body :deep(h1), .markdown-body :deep(h2), .markdown-body :deep(h3), .markdown-body :deep(h4) { margin: .9rem 0 .45rem; color: var(--color-text-primary); line-height: 1.4; }
.markdown-body :deep(h1:first-child), .markdown-body :deep(h2:first-child), .markdown-body :deep(h3:first-child), .markdown-body :deep(p:first-child) { margin-top: 0; }
.markdown-body :deep(h1) { font-size: 1.15rem; }
.markdown-body :deep(h2) { font-size: 1rem; }
.markdown-body :deep(h3), .markdown-body :deep(h4) { font-size: .9rem; }
.markdown-body :deep(p) { margin: .4rem 0; color: var(--color-text-secondary); }
.markdown-body :deep(ul), .markdown-body :deep(ol) { margin: .4rem 0; padding-left: 1.35rem; color: var(--color-text-secondary); }
.markdown-body :deep(blockquote) { margin: .5rem 0; padding: .3rem .75rem; border-left: 3px solid var(--color-accent-line); background: var(--color-accent-soft); color: var(--color-text-secondary); }
.markdown-body :deep(code) { padding: .1rem .3rem; border-radius: .25rem; background: var(--color-fill); color: var(--color-text-primary); font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace; font-size: .76rem; }
.markdown-body :deep(pre) { margin: .55rem 0; padding: .8rem; overflow-x: auto; border-radius: var(--radius-sm); background: var(--color-code-bg); }
.markdown-body :deep(pre code) { padding: 0; background: transparent; color: var(--color-code-text); line-height: 1.6; }
.markdown-body :deep(a) { color: var(--color-accent); text-decoration: underline; }
.markdown-body :deep(hr) { margin: .8rem 0; border: 0; border-top: 1px solid var(--color-border); }
.state-error { margin: 0; color: var(--color-danger); font-size: .78rem; }
.state-error :deep(.el-button) { color: var(--color-danger); }
@media (max-width: 40rem) {
  .version-row { grid-template-columns: auto minmax(0, 1fr); }
  .version-row__action { grid-column: 1 / -1; justify-self: end; }
}
</style>

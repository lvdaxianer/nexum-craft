<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { ElButton, ElDrawer, ElEmpty, ElPagination, ElTag } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useScenarioTemplateStore } from '../stores/scenario-template.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const props = defineProps<{ open: boolean; templateId: string | null }>()
const emit = defineEmits<{ close: [] }>()
const store = useScenarioTemplateStore()
const view = shallowRef<'list' | 'detail'>('list')
const selectedVersion = shallowRef<number | null>(null)
const versionState = computed(() => props.templateId ? store.versionStates[props.templateId] : undefined)
const template = computed(() => props.templateId ? store.findTemplate(props.templateId) : undefined)
const detailBusy = computed(() => Boolean(versionState.value?.detailLoading))

watch(() => [props.open, props.templateId] as const, ([open, id]) => {
  if (!open || !id) return
  view.value = 'list'
  selectedVersion.value = null
  void store.loadTemplateVersions(id)
}, { immediate: true })

function close(): void {
  if (detailBusy.value) return
  view.value = 'list'
  selectedVersion.value = null
  emit('close')
}

async function openDetail(version: number): Promise<void> {
  if (!props.templateId || detailBusy.value) return
  selectedVersion.value = version
  view.value = 'detail'
  await store.loadTemplateVersion(props.templateId, version)
}

function backToList(): void {
  if (!detailBusy.value) view.value = 'list'
}

function retryList(): void {
  if (props.templateId) void store.loadTemplateVersions(props.templateId)
}

function retryDetail(): void {
  if (props.templateId && selectedVersion.value != null) void store.loadTemplateVersion(props.templateId, selectedVersion.value)
}

function changePage(page: number): void {
  if (props.templateId && !versionState.value?.loading) void store.loadTemplateVersions(props.templateId, { page })
}

function formatDate(value: string): string {
  return new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(value))
}
</script>

<template>
  <ElDrawer
    data-testid="scenario-template-version-history-drawer"
    class="scenario-template-version-drawer"
    :model-value="open"
    size="min(100%, 42rem)"
    :show-close="false"
    :close-on-press-escape="!detailBusy"
    @close="close"
  >
    <template #header>
      <div class="version-drawer__heading">
        <div>
          <span class="resource-kicker">SCENARIO TEMPLATE VERSION HISTORY</span>
          <h3>{{ view === 'list' ? t('mk.versionRecord') : t('mk.versionDetailTitle') }}</h3>
        </div>
        <div class="version-drawer__heading-side">
          <span v-if="versionState && view === 'list'" class="version-drawer__count">{{ t('mk.versionCount', { count: versionState.total }) }}</span>
          <ElButton text :aria-label="t('mk.closeVersionHistory')" :disabled="detailBusy" @click="close">×</ElButton>
        </div>
      </div>
    </template>

    <div v-if="template" class="version-drawer__target">
      <span class="version-drawer__target-icon" aria-hidden="true">{{ template.icon || '✦' }}</span>
      <div class="version-drawer__target-info">
        <span class="version-drawer__target-label">{{ t('sc.currentTemplate') }}</span>
        <strong :title="template.name">{{ template.name }}</strong>
      </div>
      <span class="version-drawer__target-version">{{ t('mk.currentV', { version: template.publishedVersion }) }}</span>
    </div>

    <template v-if="view === 'list'">
      <p v-if="versionState?.error" class="state-error" role="alert">{{ versionState.error }} <ElButton text @click="retryList">{{ t('common.retry') }}</ElButton></p>
      <ListSkeleton v-else-if="versionState?.loading && !versionState.items.length" variant="row" :count="3" />
      <ListSkeleton v-else-if="!versionState" variant="row" :count="3" />
      <ElEmpty v-else-if="!versionState.items.length" :description="t('mk.versionEmpty')" />
      <template v-else>
        <div class="version-list" :aria-label="t('sc.versionListAria')" :aria-busy="versionState.loading">
          <button
            v-for="item in versionState.items"
            :key="item.version"
            type="button"
            class="version-row"
            :class="{ 'version-row--current': item.current }"
            :data-testid="`scenario-template-version-row-v${item.version}`"
            :disabled="detailBusy"
            @click="openDetail(item.version)"
          >
            <span class="version-row__badge"><strong>v{{ item.version }}</strong></span>
            <span class="version-row__body">
              <span class="version-row__title">
                <strong>{{ item.current ? t('mk.currentEffective') : t('mk.historySnapshot') }}</strong>
                <ElTag v-if="item.current" size="small" type="success" effect="light">{{ t('mk.currentVersionBadge') }}</ElTag>
              </span>
              <span class="version-row__meta">{{ t('sc.versionMeta', { prompt: item.promptVersion, skills: item.skillCount, at: formatDate(item.publishedAt) }) }}</span>
            </span>
            <span class="version-row__action">{{ t('mk.viewDetail') }} <span aria-hidden="true">›</span></span>
          </button>
        </div>
        <div v-if="versionState.total > versionState.pageSize" class="version-pagination">
          <ElPagination
            data-testid="scenario-template-version-pagination"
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
        <ElButton text data-testid="scenario-template-version-back" :disabled="detailBusy" @click="backToList">{{ t('mk.backToVersionList') }}</ElButton>
        <span class="version-detail__readonly">{{ t('mk.readonlySnapshot') }}</span>
      </div>
      <p v-if="versionState?.detailError" class="state-error" role="alert">{{ versionState.detailError }} <ElButton text @click="retryDetail">{{ t('common.retry') }}</ElButton></p>
      <ListSkeleton v-else-if="detailBusy" variant="row" :count="4" />
      <div v-else-if="versionState?.detail" data-testid="scenario-template-version-detail" class="version-detail">
        <div class="version-detail__heading">
          <div>
            <span class="resource-kicker">SCENARIO TEMPLATE SNAPSHOT</span>
            <div class="version-detail__title-row">
              <h4>v{{ versionState.detail.version }} · {{ versionState.detail.name }}</h4>
              <ElTag v-if="versionState.detail.current" size="small" type="success" effect="light">{{ t('mk.currentVersion') }}</ElTag>
            </div>
          </div>
          <span class="version-detail__hash" :title="versionState.detail.contentHash">{{ versionState.detail.contentHash.slice(0, 12) }}…</span>
        </div>
        <p class="version-detail__meta">{{ t('sc.publisher', { name: versionState.detail.publishedBy, at: formatDate(versionState.detail.publishedAt) }) }}</p>
        <section class="version-detail__section">
          <h5>{{ t('sc.promptSnapshot', { v: versionState.detail.promptVersion }) }}</h5>
          <pre>{{ versionState.detail.promptContent }}</pre>
        </section>
        <section class="version-detail__section">
          <h5>{{ t('sc.skillSnapshot', { n: versionState.detail.skills.length }) }}</h5>
          <ElEmpty v-if="!versionState.detail.skills.length" :description="t('sc.noSkillsBound')" />
          <ul v-else class="skill-list">
            <li v-for="skill in versionState.detail.skills" :key="skill.skillId">
              <strong>{{ skill.skillName }}</strong><span>v{{ skill.skillVersion }}</span>
            </li>
          </ul>
        </section>
      </div>
      <ElEmpty v-else :description="t('mk.noVersionDetail')" />
    </template>
  </ElDrawer>
</template>

<style lang="scss" scoped>
.scenario-template-version-drawer :deep(.el-drawer) { border-left: 1px solid var(--color-border-strong); background: var(--color-surface); box-shadow: var(--shadow-xl); }
.scenario-template-version-drawer :deep(.el-drawer__header) { margin: 0; padding: 1.15rem 1.35rem .9rem; border-bottom: 1px solid var(--color-border); color: inherit; }
.scenario-template-version-drawer :deep(.el-drawer__body) { padding: 1.1rem 1.35rem 1.35rem; }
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
.version-row:hover:not(:disabled), .version-row:focus-visible:not(:disabled) { border-color: var(--color-accent-line); box-shadow: var(--shadow-panel); }
.version-row:disabled { cursor: not-allowed; opacity: .65; }
.version-row--current { border-color: var(--color-accent-line); background: linear-gradient(100deg, var(--color-accent-soft), transparent 55%), var(--color-surface); }
.version-row__badge { display: grid; width: 2.9rem; height: 2.9rem; place-items: center; border-radius: var(--radius-md); background: var(--color-fill); color: var(--color-text-secondary); }
.version-row--current .version-row__badge { background: var(--color-accent-soft-strong); color: var(--color-accent); }
.version-row__body { display: grid; min-width: 0; gap: .3rem; }
.version-row__title { display: flex; align-items: center; gap: .45rem; color: var(--color-text-primary); font-size: .82rem; }
.version-row__meta { overflow: hidden; color: var(--color-text-muted); font-size: .7rem; text-overflow: ellipsis; white-space: nowrap; }
.version-row__action { display: inline-flex; align-items: center; gap: .2rem; color: var(--color-text-muted); font-size: .7rem; white-space: nowrap; }
.version-row__action span { color: var(--color-accent); font-size: 1.25rem; line-height: 1; }
.version-pagination { display: flex; justify-content: center; padding-top: .9rem; }
.version-detail__nav { display: flex; align-items: center; justify-content: space-between; margin-bottom: .85rem; }
.version-detail__nav :deep(.el-button) { padding-left: 0; color: var(--color-text-secondary); font-size: .76rem; }
.version-detail__readonly { color: var(--color-text-muted); font-size: .68rem; }
.version-detail { display: grid; gap: .8rem; }
.version-detail__heading { display: flex; align-items: end; justify-content: space-between; gap: .8rem; }
.version-detail__title-row { display: flex; align-items: center; gap: .55rem; margin-top: .25rem; }
.version-detail__heading h4 { margin: 0; color: var(--color-text-primary); font-size: 1.15rem; }
.version-detail__hash { padding: .2rem .55rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-size: .66rem; }
.version-detail__meta { margin: 0; color: var(--color-text-muted); font-size: .72rem; }
.version-detail__section { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
.version-detail__section h5 { margin: 0; padding: .65rem .85rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); color: var(--color-text-secondary); font-size: .74rem; }
.version-detail__section pre { max-height: 18rem; margin: 0; overflow: auto; padding: .9rem; color: var(--color-text-secondary); font: inherit; font-size: .78rem; line-height: 1.65; white-space: pre-wrap; }
.version-detail__section :deep(.el-empty) { padding: 1.2rem 0; }
.skill-list { display: grid; gap: .5rem; margin: 0; padding: .75rem .9rem; list-style: none; }
.skill-list li { display: flex; justify-content: space-between; gap: .5rem; color: var(--color-text-secondary); font-size: .76rem; }
.skill-list li span { color: var(--color-text-muted); }
.state-error { margin: 0; color: var(--color-danger); font-size: .78rem; }
</style>

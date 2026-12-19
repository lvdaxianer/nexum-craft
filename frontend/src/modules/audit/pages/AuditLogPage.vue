<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElDrawer, ElInput, ElOption, ElPagination, ElSelect } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useAuditStore } from '../stores/audit.store'
import type { AuditRecord, AuditResult, AuditType } from '../api'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const route = useRoute()
const router = useRouter()
const store = useAuditStore()
const { auditPage, errorMessage, isDetailRefreshing, isRefreshing, selectedAudit } = storeToRefs(store)
const keyword = shallowRef(String(route.query.q || ''))
const result = shallowRef<'' | AuditResult>(route.query.result === 'failed' ? 'failed' : route.query.result === 'success' ? 'success' : '')
const activeType = shallowRef<AuditType>(route.query.type === 'LOGIN' ? 'LOGIN' : 'OPERATION')
const currentPage = shallowRef(Number(route.query.page) || 1)
const pageData = computed(() => auditPage.value)

watch([keyword, result, currentPage, activeType], () => {
  void router.replace({ query: { ...route.query, q: keyword.value || undefined, result: result.value || undefined, type: activeType.value, page: currentPage.value > 1 ? String(currentPage.value) : undefined } })
  void store.loadAudits({ auditType: activeType.value, keyword: keyword.value, result: result.value || undefined, page: currentPage.value, pageSize: store.pageSize })
}, { immediate: true })
watch([keyword, result], () => { currentPage.value = 1 })
watch(() => route.query.type, (type) => {
  const nextType: AuditType = type === 'LOGIN' ? 'LOGIN' : 'OPERATION'
  if (nextType !== activeType.value) activeType.value = nextType
})
watch(() => route.query.event, (id) => { void store.selectAudit(id ? String(id) : null) }, { immediate: true })

/**
 * 切换审计日志类型并回到第一页。
 *
 * @param type 要查看的审计日志类型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
function changeAuditType(type: AuditType) {
  if (activeType.value === type) return
  activeType.value = type
  currentPage.value = 1
  void store.selectAudit(null)
  if (route.query.event) {
    const query = { ...route.query }
    delete query.event
    void router.replace({ query })
  }
}

function openDetail(id: string) {
  void store.selectAudit(id)
  void router.replace({ query: { ...route.query, event: id } })
}

function closeDetail() {
  void store.selectAudit(null)
  const query = { ...route.query }
  delete query.event
  void router.replace({ query })
}

/**
 * 获取审计日志类型的中文名称。
 *
 * @param type 审计日志类型
 * @returns 日志类型中文名称
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
function getAuditTypeLabel(type: AuditType) {
  return type === 'LOGIN' ? t('au.typeLogin') : t('au.typeOperation')
}

/**
 * 生成审计列表行的辅助技术名称。
 *
 * @param audit 审计记录
 * @returns 包含动作、对象和结果的行名称
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
function getAuditRowLabel(audit: AuditRecord) {
  return t('au.auditDetailSummary', { type: getAuditTypeLabel(audit.auditType), actor: audit.actor, action: audit.action, target: audit.target, result: audit.result === 'success' ? t('au.resultSuccess') : t('au.resultFailed') })
}
</script>

<template>
  <div class="audit-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">AUDIT / PLATFORM ACTIVITY</p>
        <h1>{{ t('au.pageTitle') }}</h1>
      </div>
      <p class="page-heading__desc">{{ t('au.pageDesc') }}<span>{{ t('au.retention') }}</span></p>
    </section>

    <p v-if="errorMessage" class="audit-error" role="alert">{{ errorMessage }} <ElButton data-testid="audit-retry" link type="primary" :disabled="isRefreshing" @click="store.loadAudits({ auditType: activeType, keyword, result: result || undefined, page: currentPage, pageSize: store.pageSize })">{{ t('common.retry') }}</ElButton></p>

    <section id="audit-log-panel" class="audit-panel" :aria-label="t('au.panelAria')" role="tabpanel">
      <div class="audit-panel__toolbar">
        <div class="audit-tabs" role="tablist" :aria-label="t('au.tabsAria')">
          <button data-testid="audit-tab-login" class="audit-tab" :class="{ 'is-active': activeType === 'LOGIN' }" type="button" role="tab" :aria-selected="activeType === 'LOGIN'" aria-controls="audit-log-panel" @click="changeAuditType('LOGIN')">{{ t('au.loginTab') }}</button>
          <button data-testid="audit-tab-operation" class="audit-tab" :class="{ 'is-active': activeType === 'OPERATION' }" type="button" role="tab" :aria-selected="activeType === 'OPERATION'" aria-controls="audit-log-panel" @click="changeAuditType('OPERATION')">{{ t('au.operationTab') }}</button>
        </div>
        <div class="audit-toolbar" :aria-label="t('au.filterAria')">
          <ElInput v-model="keyword" class="audit-toolbar__search" clearable :placeholder="t('au.searchPlaceholder')" :aria-label="t('au.searchPlaceholder')" />
          <ElSelect v-model="result" class="audit-toolbar__result" :placeholder="t('au.allResults')" :aria-label="t('au.colResult')">
            <ElOption value="" :label="t('au.allResults')" />
            <ElOption value="success" :label="t('au.resultSuccess')" />
            <ElOption value="failed" :label="t('au.resultFailed')" />
          </ElSelect>
          <span class="audit-count">{{ t('au.totalRecords', { count: pageData.total }) }}</span>
        </div>
      </div>

      <div class="audit-table__header" aria-hidden="true">
        <span>{{ t('au.colType') }}</span>
        <span>{{ t('au.colAction') }}</span>
        <span>{{ t('au.colActor') }}</span>
        <span>{{ t('au.colTarget') }}</span>
        <span>{{ t('au.colTime') }}</span>
        <span>IP / TraceId</span>
        <span class="audit-table__result">{{ t('au.colResult') }}</span>
      </div>

      <ListSkeleton v-if="isRefreshing && !pageData.total" variant="row" :count="5" />
      <div v-else-if="pageData.items.length" class="audit-rows">
        <button v-for="audit in pageData.items" :key="audit.id" class="audit-row" :data-audit-id="audit.id" type="button" :aria-label="getAuditRowLabel(audit)" @click="openDetail(audit.id)">
          <span class="audit-cell audit-cell--type"><span class="audit-type-badge" :class="`is-${audit.auditType.toLowerCase()}`">{{ getAuditTypeLabel(audit.auditType) }}</span></span>
          <span class="audit-cell audit-cell--action" :title="audit.action">{{ audit.action }}</span>
          <span class="audit-cell audit-cell--actor">
            <strong :title="audit.actor">{{ audit.actor }}</strong>
            <small :title="audit.actorAccount">{{ audit.actorAccount }}</small>
          </span>
          <span class="audit-cell audit-cell--target">
            <strong :title="audit.target">{{ audit.target }}</strong>
            <small>{{ audit.scope }}</small>
          </span>
          <time class="audit-cell audit-cell--time">{{ audit.time }}</time>
          <span class="audit-cell audit-cell--network">
            <span class="audit-ip" :title="audit.ip">IP：{{ audit.ip }}</span>
            <span class="audit-trace" :title="audit.traceId">TraceId：{{ audit.traceId }}</span>
          </span>
          <span class="audit-cell audit-cell--result">
            <span class="result-badge" :class="`is-${audit.result}`"><i aria-hidden="true"></i>{{ audit.result === 'success' ? t('au.resultSuccess') : t('au.resultFailed') }}</span>
            <span class="audit-arrow" aria-hidden="true">›</span>
          </span>
        </button>
      </div>
      <div v-else class="empty-state"><strong>{{ t('au.emptyTitle') }}</strong><span>{{ t('au.emptyDesc') }}</span><ElButton link type="primary" @click="keyword = ''; result = ''">{{ t('common.clearFilters') }}</ElButton></div>
      <footer class="pagination"><span>{{ t('au.pageInfo', { page: pageData.page, totalPages: pageData.totalPages }) }}</span><ElPagination :current-page="pageData.page" :page-size="store.pageSize" :total="pageData.total" layout="prev, pager, next" @current-change="(page: number) => { currentPage = page }" /></footer>
    </section>

    <ElDrawer :model-value="Boolean(selectedAudit) || isDetailRefreshing" size="min(100%, 34rem)" :show-close="false" destroy-on-close class="audit-detail-drawer" @close="closeDetail">
      <template #header>
        <div class="detail-drawer__heading">
          <div>
            <span class="page-heading__eyebrow">AUDIT EVENT</span>
            <h2>{{ selectedAudit?.auditType === 'LOGIN' ? t('au.loginDetail') : t('au.operationDetail') }}</h2>
          </div>
          <ElButton text :aria-label="t('au.closeDetail')" @click="closeDetail">×</ElButton>
        </div>
      </template>
      <ListSkeleton v-if="isDetailRefreshing" variant="row" :count="4" />
      <dl v-else-if="selectedAudit">
        <div><dt>{{ t('au.logType') }}</dt><dd>{{ selectedAudit.auditType === 'LOGIN' ? t('au.loginTab') : t('au.operationTab') }}</dd></div>
        <div><dt>{{ t('au.colAction') }}</dt><dd>{{ selectedAudit.action }}</dd></div>
        <div><dt>{{ t('au.colActor') }}</dt><dd>{{ selectedAudit.actor }} · {{ selectedAudit.actorAccount }}</dd></div>
        <div><dt>{{ t('au.clientIp') }}</dt><dd>{{ selectedAudit.ip }}</dd></div>
        <div><dt>{{ t('au.client') }}</dt><dd>{{ selectedAudit.userAgent }}</dd></div>
        <div><dt>{{ t('au.colTarget') }}</dt><dd>{{ selectedAudit.target }}</dd></div>
        <div><dt>{{ t('au.scope') }}</dt><dd>{{ selectedAudit.scope }}</dd></div>
        <div><dt>{{ t('au.colTime') }}</dt><dd>{{ selectedAudit.time }}</dd></div>
        <div><dt>{{ t('au.traceId') }}</dt><dd class="detail-drawer__mono">{{ selectedAudit.traceId }}</dd></div>
        <div><dt>{{ t('au.details') }}</dt><dd class="detail-drawer__mono">{{ selectedAudit.details }}</dd></div>
      </dl>
    </ElDrawer>
  </div>
</template>

<style lang="scss" scoped>
$audit-grid: 3.5rem minmax(7rem, 1.15fr) minmax(6.5rem, 1fr) minmax(7rem, 1.15fr) 9.5rem minmax(7.5rem, 1fr) 4.5rem;

.audit-page { display: grid; gap: 0.9rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow { margin: 0 0 0.3rem; color: var(--color-accent); font-size: 0.63rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: 1.35rem; letter-spacing: -0.04em; }
.page-heading__desc { margin: 0; color: var(--color-text-secondary); font-size: 0.75rem; line-height: 1.6; text-align: right; }
.page-heading__desc span { margin-left: 0.6rem; color: var(--color-text-muted); font-size: 0.7rem; white-space: nowrap; }
.audit-error { margin: 0; padding: 0.7rem 0.85rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-md); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.74rem; }
.audit-panel { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.audit-panel__toolbar { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.65rem 1rem; padding: 0.65rem 0.85rem; border-bottom: 1px solid var(--color-border); }
.audit-tabs { display: flex; gap: 0.15rem; width: fit-content; padding: 0.18rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.audit-tab { min-width: 4.6rem; min-height: 1.8rem; padding: 0 0.75rem; border: 1px solid transparent; border-radius: calc(var(--radius-md) - 0.15rem); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.72rem; font-weight: 600; }
.audit-tab:hover, .audit-tab:focus-visible { color: var(--color-accent); }
.audit-tab.is-active { border-color: var(--color-border); background: var(--color-surface); color: var(--color-accent); box-shadow: 0 1px 2px rgba(20, 32, 24, 0.05); }
.audit-toolbar { display: flex; align-items: center; gap: 0.5rem; }
.audit-toolbar__search { width: 15rem; }
.audit-toolbar__result { width: 7.8rem; }
.audit-toolbar :deep(.el-input__wrapper), .audit-toolbar :deep(.el-select__wrapper) { min-height: 2rem; background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; font-size: 0.75rem; }
.audit-count { margin-left: 0.2rem; color: var(--color-text-muted); font-size: 0.7rem; white-space: nowrap; }
.audit-table__header { display: grid; grid-template-columns: $audit-grid; gap: 0.85rem; padding: 0.55rem 1rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); color: var(--color-text-muted); font-size: 0.68rem; font-weight: 600; }
.audit-table__result { text-align: right; }
.audit-row { display: grid; grid-template-columns: $audit-grid; align-items: center; gap: 0.85rem; width: 100%; padding: 0.68rem 1rem; border: 0; border-bottom: 1px solid var(--color-fill); background: transparent; color: var(--color-text-secondary); cursor: pointer; text-align: left; transition: background 140ms ease; }
.audit-row:last-child { border-bottom: 0; }
.audit-row:hover, .audit-row:focus-visible { background: var(--color-fill-subtle); }
.audit-cell { min-width: 0; font-size: 0.78rem; }
.audit-type-badge { display: inline-block; padding: 0.15rem 0.42rem; border-radius: var(--radius-sm); font-size: 0.68rem; font-weight: 600; line-height: 1.4; white-space: nowrap; }
.audit-type-badge.is-login { background: var(--color-cool-soft); color: var(--color-cool); }
.audit-type-badge.is-operation { border: 1px solid var(--color-border); background: var(--color-surface-inset); color: var(--color-text-secondary); }
.audit-cell--action { overflow: hidden; color: var(--color-text-primary); font-weight: 600; text-overflow: ellipsis; white-space: nowrap; }
.audit-cell--actor, .audit-cell--target { display: grid; gap: 0.12rem; }
.audit-cell--actor strong, .audit-cell--target strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.78rem; font-weight: 500; text-overflow: ellipsis; white-space: nowrap; }
.audit-cell--actor small, .audit-cell--target small { overflow: hidden; color: var(--color-text-muted); font-size: 0.68rem; text-overflow: ellipsis; white-space: nowrap; }
.audit-cell--time { color: var(--color-text-secondary); font-size: 0.72rem; font-variant-numeric: tabular-nums; white-space: nowrap; }
.audit-cell--network { display: grid; gap: 0.12rem; color: var(--color-text-muted); font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.66rem; }
.audit-ip, .audit-trace { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.audit-cell--result { display: flex; align-items: center; justify-content: flex-end; gap: 0.4rem; }
.result-badge { display: inline-flex; align-items: center; gap: 0.32rem; font-size: 0.73rem; font-weight: 500; white-space: nowrap; }
.result-badge i { width: 0.38rem; height: 0.38rem; border-radius: 50%; background: currentcolor; }
.result-badge.is-success { color: var(--color-accent); }
.result-badge.is-failed { color: var(--color-danger); }
.audit-arrow { color: var(--color-text-muted); font-size: 1rem; line-height: 1; opacity: 0.6; }
.empty-state { display: grid; place-items: center; gap: 0.4rem; min-height: 16rem; color: var(--color-text-secondary); font-size: 0.78rem; text-align: center; }
.empty-state strong { color: var(--color-text-primary); }
.empty-state .el-button { margin-top: 0.5rem; font-size: 0.74rem; }
.pagination { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.7rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.7rem; }
.pagination :deep(.el-pagination) { justify-content: flex-end; }
.audit-detail-drawer .detail-drawer__heading { display: flex; flex: 1; align-items: start; justify-content: space-between; gap: 1rem; }
.detail-drawer__heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 1.15rem; letter-spacing: -0.02em; }
.detail-drawer__heading :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.detail-drawer__loading { margin: 0; color: var(--color-text-secondary); font-size: 0.8rem; }
.audit-detail-drawer dl { margin: 0; }
.audit-detail-drawer dl > div { display: grid; grid-template-columns: 4.8rem minmax(0, 1fr); gap: 1rem; padding: 0.75rem 0; border-bottom: 1px solid var(--color-fill); }
.audit-detail-drawer dl > div:last-child { border-bottom: 0; }
.audit-detail-drawer dt { color: var(--color-text-muted); font-size: 0.74rem; }
.audit-detail-drawer dd { margin: 0; color: var(--color-text-primary); font-size: 0.8rem; line-height: 1.6; overflow-wrap: anywhere; }
.audit-detail-drawer .detail-drawer__mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.74rem; }

@media (max-width: 64rem) {
  .audit-panel__toolbar { align-items: stretch; flex-direction: column; }
  .audit-toolbar { flex-wrap: wrap; }
  .audit-toolbar__search { flex: 1; width: auto; }
  .audit-table__header { display: none; }
  .audit-row { grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 0.45rem 1rem; padding: 0.85rem 1rem; }
  .audit-cell--type { grid-column: 1; grid-row: 1; }
  .audit-cell--action { grid-column: 1 / -1; grid-row: 2; font-size: 0.84rem; }
  .audit-cell--actor { grid-column: 1; grid-row: 3; }
  .audit-cell--target { grid-column: 2; grid-row: 3; }
  .audit-cell--time { grid-column: 1; grid-row: 4; }
  .audit-cell--network { grid-column: 2; grid-row: 4; }
  .audit-cell--result { grid-column: 2; grid-row: 1; }
}

@media (max-width: 40rem) {
  .page-heading { align-items: flex-start; flex-direction: column; gap: 0.35rem; }
  .page-heading__desc { text-align: left; }
  .page-heading__desc span { display: block; margin-left: 0; }
  .audit-toolbar { align-items: stretch; flex-direction: column; }
  .audit-toolbar__search, .audit-toolbar__result { width: 100%; }
  .audit-row { grid-template-columns: minmax(0, 1fr); }
  .audit-cell--type, .audit-cell--action, .audit-cell--actor, .audit-cell--target, .audit-cell--time, .audit-cell--network, .audit-cell--result { grid-column: 1; grid-row: auto; }
  .audit-cell--result { justify-content: flex-start; }
  .pagination { align-items: flex-start; flex-direction: column; }
}
</style>

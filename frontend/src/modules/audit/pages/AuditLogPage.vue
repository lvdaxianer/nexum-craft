<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElDialog, ElInput, ElOption, ElPagination, ElSelect } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useAuditStore } from '../stores/audit.store'
import type { AuditRecord, AuditResult, AuditType } from '../api'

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
  return type === 'LOGIN' ? '登录' : '操作'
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
  return `查看${getAuditTypeLabel(audit.auditType)}日志：${audit.actor}，${audit.action}，${audit.target}，${audit.result === 'success' ? '成功' : '失败'}`
}
</script>

<template>
  <div class="audit-page">
    <section class="page-heading"><div><p class="page-heading__eyebrow">AUDIT / PLATFORM ACTIVITY</p><h1>审计记录</h1><p>记录登录会话与人员、项目、工作区和资源权限的关键操作。</p></div><span class="page-heading__scope">保留策略：180 天</span></section>
    <div class="audit-tabs" role="tablist" aria-label="审计日志类型">
      <button data-testid="audit-tab-login" class="audit-tab" :class="{ 'is-active': activeType === 'LOGIN' }" type="button" role="tab" :aria-selected="activeType === 'LOGIN'" aria-controls="audit-log-panel" @click="changeAuditType('LOGIN')">登录日志</button>
      <button data-testid="audit-tab-operation" class="audit-tab" :class="{ 'is-active': activeType === 'OPERATION' }" type="button" role="tab" :aria-selected="activeType === 'OPERATION'" aria-controls="audit-log-panel" @click="changeAuditType('OPERATION')">操作日志</button>
    </div>
    <section class="audit-toolbar" aria-label="审计筛选"><label><span>搜索</span><ElInput v-model="keyword" clearable placeholder="搜索操作者、动作或对象" /></label><label><span>结果</span><ElSelect v-model="result" placeholder="全部结果"><ElOption value="" label="全部结果" /><ElOption value="success" label="成功" /><ElOption value="failed" label="失败" /></ElSelect></label><span class="audit-count">共 {{ pageData.total }} 条记录</span></section>
    <p v-if="errorMessage" class="audit-error" role="alert">{{ errorMessage }} <ElButton data-testid="audit-retry" link type="primary" :disabled="isRefreshing" @click="store.loadAudits({ auditType: activeType, keyword, result: result || undefined, page: currentPage, pageSize: store.pageSize })">重试</ElButton></p>
    <section id="audit-log-panel" class="audit-panel" aria-label="审计记录列表" role="tabpanel">
      <div class="audit-table__header"><span>日志类型 / 动作</span><span>结果</span><span>操作者、对象、时间、IP 与 TraceId</span><span></span></div>
      <ListSkeleton v-if="isRefreshing && !pageData.total" variant="row" :count="5" />
      <div v-else-if="pageData.items.length" class="audit-rows">
        <button v-for="audit in pageData.items" :key="audit.id" class="audit-row" :data-audit-id="audit.id" type="button" :aria-label="getAuditRowLabel(audit)" @click="openDetail(audit.id)">
          <span class="audit-row__main">
            <span class="audit-type-badge" :class="`is-${audit.auditType.toLowerCase()}`">{{ getAuditTypeLabel(audit.auditType) }}</span>
            <span class="audit-action">{{ audit.action }}</span>
            <span class="result-badge" :class="`is-${audit.result}`">{{ audit.result === 'success' ? '成功' : '失败' }}</span>
            <span class="audit-arrow" aria-hidden="true">↗</span>
          </span>
          <span class="audit-row__meta">
            <span class="audit-meta__actor"><strong>{{ audit.actor }}</strong><small>{{ audit.actorAccount }}</small></span>
            <span class="audit-meta__target"><strong>{{ audit.target }}</strong><small>{{ audit.scope }}</small></span>
            <time class="audit-meta__time">{{ audit.time }}</time>
            <span class="audit-meta__ip" :title="audit.ip">IP：{{ audit.ip }}</span>
            <span class="audit-meta__trace" :title="audit.traceId">TraceId：{{ audit.traceId }}</span>
          </span>
        </button>
      </div>
      <div v-else class="empty-state"><strong>没有匹配的审计记录</strong><span>调整搜索关键词或结果筛选后重试。</span><ElButton link type="primary" @click="keyword = ''; result = ''">清除筛选</ElButton></div>
      <footer class="pagination"><span>第 {{ pageData.page }} 页 / 共 {{ pageData.totalPages }} 页</span><ElPagination :current-page="pageData.page" :page-size="store.pageSize" :total="pageData.total" layout="prev, pager, next" @current-change="(page: number) => { currentPage = page }" /></footer>
    </section>

    <ElDialog :model-value="Boolean(selectedAudit) || isDetailRefreshing" :teleported="false" :show-close="false" class="audit-detail-dialog" @close="closeDetail">
      <template #header><div class="detail-dialog__heading"><div><span class="page-heading__eyebrow">AUDIT EVENT</span><h2>{{ selectedAudit?.auditType === 'LOGIN' ? '登录详情' : '操作详情' }}</h2></div><ElButton text aria-label="关闭详情" @click="closeDetail">×</ElButton></div></template>
      <p v-if="isDetailRefreshing" role="status">正在加载详情…</p><dl v-else-if="selectedAudit"><div><dt>日志类型</dt><dd>{{ selectedAudit.auditType === 'LOGIN' ? '登录日志' : '操作日志' }}</dd></div><div><dt>动作</dt><dd>{{ selectedAudit.action }}</dd></div><div><dt>操作者</dt><dd>{{ selectedAudit.actor }} · {{ selectedAudit.actorAccount }}</dd></div><div><dt>客户端 IP</dt><dd>{{ selectedAudit.ip }}</dd></div><div><dt>客户端</dt><dd>{{ selectedAudit.userAgent }}</dd></div><div><dt>对象</dt><dd>{{ selectedAudit.target }}</dd></div><div><dt>作用域</dt><dd>{{ selectedAudit.scope }}</dd></div><div><dt>时间</dt><dd>{{ selectedAudit.time }}</dd></div><div><dt>追踪标识</dt><dd>{{ selectedAudit.traceId }}</dd></div><div><dt>详情</dt><dd>{{ selectedAudit.details }}</dd></div></dl>
    </ElDialog>
  </div>
</template>

<style lang="scss" scoped>
.audit-page { display: grid; gap: 1.25rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.55rem, 3.5vw, 2.1rem); letter-spacing: -0.07em; }
.page-heading p:last-child { margin: 0.7rem 0 0; color: var(--color-text-secondary); line-height: 1.6; }
.page-heading__scope { color: var(--color-text-muted); font-size: 0.7rem; }
.audit-tabs { display: flex; gap: 0.3rem; padding: 0.3rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface-inset); }
.audit-tab { flex: 1; min-height: 2.4rem; border: 0; border-radius: calc(var(--radius-md) - 0.15rem); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.75rem; font-weight: 700; }
.audit-tab:hover, .audit-tab:focus-visible { color: var(--color-accent); }
.audit-tab.is-active { border: 1px solid var(--color-border-strong); background: var(--color-surface); color: var(--color-accent); }
.audit-toolbar { display: flex; align-items: end; gap: 0.75rem; padding: 0.85rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.audit-toolbar label { display: grid; flex: 1; gap: 0.35rem; color: var(--color-text-muted); font-size: 0.67rem; }
.audit-toolbar :deep(.el-input__wrapper), .audit-toolbar :deep(.el-select__wrapper) { min-height: 2.4rem; background: var(--color-surface-inset); }
.audit-count { padding-bottom: 0.65rem; color: var(--color-text-muted); font-size: 0.68rem; white-space: nowrap; }
.audit-error { margin: 0; padding: 0.7rem 0.85rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-md); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.72rem; }
.audit-panel { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.audit-table__header { display: grid; grid-template-columns: minmax(0, 1.4fr) auto minmax(0, 2fr) auto; align-items: center; gap: 0.8rem; padding: 0.75rem 1rem; border-bottom: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.65rem; }
.audit-row { display: grid; width: 100%; gap: 0.45rem; padding: 0.85rem 1rem; border: 0; border-bottom: 1px solid var(--color-fill); background: transparent; color: var(--color-text-secondary); cursor: pointer; text-align: left; }
.audit-row:last-child { border-bottom: 0; }
.audit-row:hover { background: var(--color-accent-soft); }
.audit-row__main { display: grid; grid-template-columns: auto minmax(0, 1fr) auto auto; align-items: center; gap: 0.7rem; min-width: 0; }
.audit-row__meta { display: flex; flex-wrap: wrap; align-items: center; gap: 0.25rem 1rem; min-width: 0; padding-left: 0.05rem; color: var(--color-text-muted); font-size: 0.64rem; }
.audit-type-badge { width: fit-content; padding: 0.22rem 0.4rem; border-radius: var(--radius-pill); font-size: 0.61rem; font-weight: 700; white-space: nowrap; }
.audit-type-badge.is-login { background: var(--color-info-soft, var(--color-surface-inset)); color: var(--color-info, var(--color-text-secondary)); }
.audit-type-badge.is-operation { background: var(--color-accent-soft); color: var(--color-accent); }
.audit-action { overflow: hidden; color: var(--color-text-primary); font-size: 0.76rem; font-weight: 700; text-overflow: ellipsis; white-space: nowrap; }
.audit-meta__actor, .audit-meta__target { display: inline-flex; align-items: baseline; gap: 0.35rem; min-width: 0; }
.audit-meta__actor strong, .audit-meta__target strong { overflow: hidden; color: var(--color-text-secondary); font-size: 0.68rem; text-overflow: ellipsis; white-space: nowrap; }
.audit-meta__actor small, .audit-meta__target small { overflow: hidden; color: var(--color-text-muted); text-overflow: ellipsis; white-space: nowrap; }
.audit-meta__time, .audit-meta__ip, .audit-meta__trace { white-space: nowrap; }
.audit-meta__trace { overflow: hidden; max-width: 16rem; text-overflow: ellipsis; }
.result-badge { width: fit-content; padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); font-size: 0.63rem; }
.result-badge.is-success { background: var(--color-accent-soft); color: var(--color-accent); }
.result-badge.is-failed { background: var(--color-danger-soft); color: var(--color-danger); }
.audit-arrow { color: var(--color-text-muted); }
.empty-state { display: grid; place-items: center; gap: 0.4rem; min-height: 16rem; color: var(--color-text-secondary); text-align: center; }
.empty-state strong { color: var(--color-text-primary); }
.empty-state .el-button { margin-top: 0.5rem; font-size: 0.72rem; }
.pagination { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.8rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.68rem; }
.pagination :deep(.el-pagination) { justify-content: flex-end; }
.audit-detail-dialog :deep(.el-dialog) { width: min(100% - 2rem, 32rem); border: 1px solid var(--color-border-strong); border-radius: var(--radius-lg); background: var(--color-surface-raised); box-shadow: var(--shadow-xl); }
.audit-detail-dialog :deep(.el-dialog__header) { margin: 0; padding: 1.25rem 1.25rem 0; }
.audit-detail-dialog :deep(.el-dialog__body) { padding: 0.85rem 1.25rem 1.25rem; }
.detail-dialog__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; padding-bottom: 0.85rem; border-bottom: 1px solid var(--color-border); }
.detail-dialog__heading h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.15rem; }
.detail-dialog__heading :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.audit-detail-dialog dl { margin: 0; }
.audit-detail-dialog dl > div { display: grid; grid-template-columns: 5rem minmax(0, 1fr); gap: 1rem; padding: 0.8rem 0; border-bottom: 1px solid var(--color-fill); }
.audit-detail-dialog dt { color: var(--color-text-muted); font-size: 0.7rem; }
.audit-detail-dialog dd { margin: 0; color: var(--color-text-secondary); font-size: 0.75rem; line-height: 1.5; }
@media (max-width: 56rem) { .audit-table__header { display: none; } .audit-row__meta { gap: 0.25rem 0.75rem; } .audit-meta__trace { max-width: 12rem; } }
@media (max-width: 40rem) { .page-heading { align-items: stretch; flex-direction: column; } .audit-toolbar { align-items: stretch; flex-direction: column; } .audit-count { padding: 0; } .audit-row { padding: 0.8rem 0.75rem; } .audit-row__main { grid-template-columns: auto minmax(0, 1fr) auto; gap: 0.5rem; } .audit-arrow { display: none; } .audit-row__meta { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 0.35rem 0.7rem; } .audit-meta__trace { grid-column: 1 / -1; max-width: 100%; } .pagination { align-items: stretch; flex-direction: column; } }
</style>

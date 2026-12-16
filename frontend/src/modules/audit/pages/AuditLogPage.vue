<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElDialog, ElInput, ElOption, ElPagination, ElSelect } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import { useAuditStore } from '../stores/audit.store'
import type { AuditResult } from '../api'

const route = useRoute()
const router = useRouter()
const store = useAuditStore()
const { auditPage, errorMessage, isDetailRefreshing, isRefreshing, selectedAudit } = storeToRefs(store)
const keyword = shallowRef(String(route.query.q || ''))
const result = shallowRef<'' | AuditResult>(route.query.result === 'failed' ? 'failed' : route.query.result === 'success' ? 'success' : '')
const currentPage = shallowRef(Number(route.query.page) || 1)
const pageData = computed(() => auditPage.value)

watch([keyword, result, currentPage], () => {
  void router.replace({ query: { ...route.query, q: keyword.value || undefined, result: result.value || undefined, page: currentPage.value > 1 ? String(currentPage.value) : undefined } })
  void store.loadAudits({ keyword: keyword.value, result: result.value || undefined, page: currentPage.value, pageSize: store.pageSize })
}, { immediate: true })
watch([keyword, result], () => { currentPage.value = 1 })
watch(() => route.query.event, (id) => { void store.selectAudit(id ? String(id) : null) }, { immediate: true })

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
</script>

<template>
  <div class="audit-page">
    <section class="page-heading"><div><p class="page-heading__eyebrow">AUDIT / PLATFORM ACTIVITY</p><h1>审计记录</h1><p>追踪人员、项目、工作区和资源权限的关键操作。</p></div><span class="page-heading__scope">保留策略：180 天</span></section>
    <section class="audit-toolbar" aria-label="审计筛选"><label><span>搜索</span><ElInput v-model="keyword" clearable placeholder="搜索操作者、动作或对象" /></label><label><span>结果</span><ElSelect v-model="result" placeholder="全部结果"><ElOption value="" label="全部结果" /><ElOption value="success" label="成功" /><ElOption value="failed" label="失败" /></ElSelect></label><span class="audit-count">共 {{ pageData.total }} 条记录</span></section>
    <p v-if="errorMessage" class="audit-error" role="alert">{{ errorMessage }} <ElButton data-testid="audit-retry" link type="primary" :disabled="isRefreshing" @click="store.loadAudits({ keyword, result: result || undefined, page: currentPage, pageSize: store.pageSize })">重试</ElButton></p>
    <section class="audit-panel" aria-label="审计记录列表">
      <div class="audit-table__header"><span>时间 / 操作者</span><span>动作</span><span>对象</span><span>结果</span><span></span></div>
      <ListSkeleton v-if="isRefreshing && !pageData.total" variant="row" :count="5" />
      <div v-else-if="pageData.items.length" class="audit-rows">
        <button v-for="audit in pageData.items" :key="audit.id" class="audit-row" :data-audit-id="audit.id" type="button" @click="openDetail(audit.id)"><span class="audit-actor"><time>{{ audit.time }}</time><strong>{{ audit.actor }}</strong></span><span class="audit-action">{{ audit.action }}</span><span class="audit-target"><strong>{{ audit.target }}</strong><small>{{ audit.scope }}</small></span><span class="result-badge" :class="`is-${audit.result}`">{{ audit.result === 'success' ? '成功' : '失败' }}</span><span class="audit-arrow" aria-hidden="true">↗</span></button>
      </div>
      <div v-else class="empty-state"><strong>没有匹配的审计记录</strong><span>调整搜索关键词或结果筛选后重试。</span><ElButton link type="primary" @click="keyword = ''; result = ''">清除筛选</ElButton></div>
      <footer class="pagination"><span>第 {{ pageData.page }} 页 / 共 {{ pageData.totalPages }} 页</span><ElPagination :current-page="pageData.page" :page-size="store.pageSize" :total="pageData.total" layout="prev, pager, next" @current-change="(page: number) => { currentPage = page }" /></footer>
    </section>

    <ElDialog :model-value="Boolean(selectedAudit) || isDetailRefreshing" :teleported="false" :show-close="false" class="audit-detail-dialog" @close="closeDetail">
      <template #header><div class="detail-dialog__heading"><div><span class="page-heading__eyebrow">AUDIT EVENT</span><h2>操作详情</h2></div><ElButton text aria-label="关闭详情" @click="closeDetail">×</ElButton></div></template>
      <p v-if="isDetailRefreshing" role="status">正在加载详情…</p><dl v-else-if="selectedAudit"><div><dt>动作</dt><dd>{{ selectedAudit.action }}</dd></div><div><dt>操作者</dt><dd>{{ selectedAudit.actor }} · {{ selectedAudit.ip }}</dd></div><div><dt>对象</dt><dd>{{ selectedAudit.target }}</dd></div><div><dt>作用域</dt><dd>{{ selectedAudit.scope }}</dd></div><div><dt>时间</dt><dd>{{ selectedAudit.time }}</dd></div><div><dt>详情</dt><dd>{{ selectedAudit.details }}</dd></div></dl>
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
.audit-toolbar { display: flex; align-items: end; gap: 0.75rem; padding: 0.85rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.audit-toolbar label { display: grid; flex: 1; gap: 0.35rem; color: var(--color-text-muted); font-size: 0.67rem; }
.audit-toolbar :deep(.el-input__wrapper), .audit-toolbar :deep(.el-select__wrapper) { min-height: 2.4rem; background: var(--color-surface-inset); }
.audit-count { padding-bottom: 0.65rem; color: var(--color-text-muted); font-size: 0.68rem; white-space: nowrap; }
.audit-error { margin: 0; padding: 0.7rem 0.85rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-md); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.72rem; }
.audit-panel { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.audit-table__header, .audit-row { display: grid; grid-template-columns: 1.35fr 1fr 1.25fr 0.55fr auto; align-items: center; gap: 0.8rem; }
.audit-table__header { padding: 0.75rem 1rem; border-bottom: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.65rem; }
.audit-row { width: 100%; padding: 0.85rem 1rem; border: 0; border-bottom: 1px solid var(--color-fill); background: transparent; color: var(--color-text-secondary); cursor: pointer; text-align: left; }
.audit-row:last-child { border-bottom: 0; }
.audit-row:hover { background: var(--color-accent-soft); }
.audit-actor, .audit-target { display: grid; gap: 0.25rem; min-width: 0; }
.audit-actor time, .audit-target small { color: var(--color-text-muted); font-size: 0.64rem; }
.audit-actor strong, .audit-target strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.75rem; text-overflow: ellipsis; white-space: nowrap; }
.audit-action { color: var(--color-text-secondary); font-size: 0.73rem; }
.audit-target small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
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
@media (max-width: 56rem) { .audit-table__header { display: none; } .audit-row { grid-template-columns: minmax(0, 1fr) auto auto; } .audit-action { display: none; } }
@media (max-width: 40rem) { .page-heading { align-items: stretch; flex-direction: column; } .audit-toolbar { align-items: stretch; flex-direction: column; } .audit-count { padding: 0; } .audit-row { grid-template-columns: minmax(0, 1fr) auto; } .audit-target { display: none; } .pagination { align-items: stretch; flex-direction: column; } }
</style>

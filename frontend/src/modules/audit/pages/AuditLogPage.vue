<script setup lang="ts">
import { computed, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElDialog } from 'element-plus'
import { useAuditStore, type AuditResult } from '../stores/audit.store'

const route = useRoute()
const router = useRouter()
const store = useAuditStore()
const { selectedAudit } = storeToRefs(store)
const keyword = shallowRef(String(route.query.q || ''))
const result = shallowRef<'' | AuditResult>(route.query.result === 'failed' ? 'failed' : route.query.result === 'success' ? 'success' : '')
const currentPage = shallowRef(Number(route.query.page) || 1)
const pageData = computed(() => store.getAuditPage(keyword.value, result.value, currentPage.value))

watch([keyword, result], () => { currentPage.value = 1 })
watch(pageData, (data) => { currentPage.value = data.safePage }, { immediate: true })
watch([keyword, result, currentPage], () => {
  void router.replace({ query: { ...route.query, q: keyword.value || undefined, result: result.value || undefined, page: currentPage.value > 1 ? String(currentPage.value) : undefined } })
})
watch(() => route.query.event, (id) => store.selectAudit(id ? String(id) : null), { immediate: true })

function openDetail(id: string) {
  store.selectAudit(id)
  void router.replace({ query: { ...route.query, event: id } })
}

function closeDetail() {
  store.selectAudit(null)
  const query = { ...route.query }
  delete query.event
  void router.replace({ query })
}
</script>

<template>
  <div class="audit-page">
    <section class="page-heading"><div><p class="page-heading__eyebrow">AUDIT / PLATFORM ACTIVITY</p><h1>审计记录</h1><p>追踪人员、项目、工作区和资源权限的关键操作。</p></div><span class="page-heading__scope">保留策略：180 天</span></section>
    <section class="audit-toolbar" aria-label="审计筛选"><label><span>搜索</span><input v-model="keyword" placeholder="搜索操作者、动作或对象" /></label><label><span>结果</span><select v-model="result"><option value="">全部结果</option><option value="success">成功</option><option value="failed">失败</option></select></label><span class="audit-count">共 {{ pageData.total }} 条记录</span></section>
    <section class="audit-panel" aria-label="审计记录列表">
      <div class="audit-table__header"><span>时间 / 操作者</span><span>动作</span><span>对象</span><span>结果</span><span></span></div>
      <div v-if="pageData.entries.length" class="audit-rows">
        <button v-for="audit in pageData.entries" :key="audit.id" class="audit-row" :data-audit-id="audit.id" type="button" @click="openDetail(audit.id)"><span class="audit-actor"><time>{{ audit.time }}</time><strong>{{ audit.actor }}</strong></span><span class="audit-action">{{ audit.action }}</span><span class="audit-target"><strong>{{ audit.target }}</strong><small>{{ audit.scope }}</small></span><span class="result-badge" :class="`is-${audit.result}`">{{ audit.result === 'success' ? '成功' : '失败' }}</span><span class="audit-arrow" aria-hidden="true">↗</span></button>
      </div>
      <div v-else class="empty-state"><strong>没有匹配的审计记录</strong><span>调整搜索关键词或结果筛选后重试。</span><button type="button" @click="keyword = ''; result = ''">清除筛选</button></div>
      <footer class="pagination"><span>第 {{ pageData.safePage }} 页 / 共 {{ pageData.totalPages }} 页</span><div><button type="button" :disabled="pageData.safePage <= 1" @click="currentPage = pageData.safePage - 1">上一页</button><button type="button" :disabled="pageData.safePage >= pageData.totalPages" @click="currentPage = pageData.safePage + 1">下一页</button></div></footer>
    </section>

    <ElDialog :model-value="Boolean(selectedAudit)" :teleported="false" :show-close="false" class="audit-detail-dialog" @close="closeDetail">
      <template #header><div class="detail-dialog__heading"><div><span class="page-heading__eyebrow">AUDIT EVENT</span><h2>操作详情</h2></div><ElButton text aria-label="关闭详情" @click="closeDetail">×</ElButton></div></template>
      <dl v-if="selectedAudit"><div><dt>动作</dt><dd>{{ selectedAudit.action }}</dd></div><div><dt>操作者</dt><dd>{{ selectedAudit.actor }} · {{ selectedAudit.ip }}</dd></div><div><dt>对象</dt><dd>{{ selectedAudit.target }}</dd></div><div><dt>作用域</dt><dd>{{ selectedAudit.scope }}</dd></div><div><dt>时间</dt><dd>{{ selectedAudit.time }}</dd></div><div><dt>详情</dt><dd>{{ selectedAudit.details }}</dd></div></dl>
    </ElDialog>
  </div>
</template>

<style lang="scss" scoped>
.audit-page { display: grid; gap: 1.25rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(2rem, 5vw, 3.25rem); letter-spacing: -0.07em; }
.page-heading p:last-child { margin: 0.7rem 0 0; color: var(--color-text-secondary); line-height: 1.6; }
.page-heading__scope { color: var(--color-text-muted); font-size: 0.7rem; }
.audit-toolbar { display: flex; align-items: end; gap: 0.75rem; padding: 0.85rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: rgba(17, 24, 39, 0.72); }
.audit-toolbar label { display: grid; flex: 1; gap: 0.35rem; color: var(--color-text-muted); font-size: 0.67rem; }
.audit-toolbar input, .audit-toolbar select { min-height: 2.4rem; padding: 0.6rem 0.7rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: rgba(15, 23, 42, 0.75); color: var(--color-text-primary); }
.audit-toolbar input:focus, .audit-toolbar select:focus { border-color: var(--color-accent); outline: none; }
.audit-count { padding-bottom: 0.65rem; color: var(--color-text-muted); font-size: 0.68rem; white-space: nowrap; }
.audit-panel { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: rgba(17, 24, 39, 0.72); }
.audit-table__header, .audit-row { display: grid; grid-template-columns: 1.35fr 1fr 1.25fr 0.55fr auto; align-items: center; gap: 0.8rem; }
.audit-table__header { padding: 0.75rem 1rem; border-bottom: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.65rem; }
.audit-row { width: 100%; padding: 0.85rem 1rem; border: 0; border-bottom: 1px solid rgba(148, 163, 184, 0.1); background: transparent; color: var(--color-text-secondary); cursor: pointer; text-align: left; }
.audit-row:last-child { border-bottom: 0; }
.audit-row:hover { background: rgba(110, 231, 183, 0.06); }
.audit-actor, .audit-target { display: grid; gap: 0.25rem; min-width: 0; }
.audit-actor time, .audit-target small { color: var(--color-text-muted); font-size: 0.64rem; }
.audit-actor strong, .audit-target strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.75rem; text-overflow: ellipsis; white-space: nowrap; }
.audit-action { color: var(--color-text-secondary); font-size: 0.73rem; }
.audit-target small { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.result-badge { width: fit-content; padding: 0.25rem 0.45rem; border-radius: 999px; font-size: 0.63rem; }
.result-badge.is-success { background: rgba(110, 231, 183, 0.1); color: var(--color-accent); }
.result-badge.is-failed { background: rgba(251, 113, 133, 0.1); color: var(--color-danger); }
.audit-arrow { color: var(--color-text-muted); }
.empty-state { display: grid; place-items: center; gap: 0.4rem; min-height: 16rem; color: var(--color-text-secondary); text-align: center; }
.empty-state strong { color: var(--color-text-primary); }
.empty-state button { margin-top: 0.5rem; border: 0; background: transparent; color: var(--color-accent); cursor: pointer; font-size: 0.72rem; }
.pagination { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.8rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.68rem; }
.pagination div { display: flex; gap: 0.4rem; }
.pagination button { min-height: 2rem; padding: 0 0.65rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.68rem; }
.pagination button:disabled { cursor: not-allowed; opacity: 0.45; }
.audit-detail-dialog :deep(.el-dialog) { width: min(100% - 2rem, 32rem); border: 1px solid var(--color-border-strong); border-radius: var(--radius-lg); background: var(--color-surface-raised); box-shadow: var(--shadow-xl); }
.audit-detail-dialog :deep(.el-dialog__header) { margin: 0; padding: 1.25rem 1.25rem 0; }
.audit-detail-dialog :deep(.el-dialog__body) { padding: 0.85rem 1.25rem 1.25rem; }
.detail-dialog__heading { display: flex; align-items: start; justify-content: space-between; gap: 1rem; padding-bottom: 0.85rem; border-bottom: 1px solid var(--color-border); }
.detail-dialog__heading h2 { margin: 0.45rem 0 0; color: var(--color-text-primary); font-size: 1.15rem; }
.detail-dialog__heading :deep(.el-button) { padding: 0; color: var(--color-text-muted); font-size: 1.4rem; line-height: 1; }
.audit-detail-dialog dl { margin: 0; }
.audit-detail-dialog dl > div { display: grid; grid-template-columns: 5rem minmax(0, 1fr); gap: 1rem; padding: 0.8rem 0; border-bottom: 1px solid rgba(148, 163, 184, 0.1); }
.audit-detail-dialog dt { color: var(--color-text-muted); font-size: 0.7rem; }
.audit-detail-dialog dd { margin: 0; color: var(--color-text-secondary); font-size: 0.75rem; line-height: 1.5; }
@media (max-width: 56rem) { .audit-table__header { display: none; } .audit-row { grid-template-columns: minmax(0, 1fr) auto auto; } .audit-action { display: none; } }
@media (max-width: 40rem) { .page-heading { align-items: stretch; flex-direction: column; } .audit-toolbar { align-items: stretch; flex-direction: column; } .audit-count { padding: 0; } .audit-row { grid-template-columns: minmax(0, 1fr) auto; } .audit-target { display: none; } .pagination { align-items: stretch; flex-direction: column; } .pagination div { justify-content: space-between; } }
</style>

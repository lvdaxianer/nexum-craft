<script setup lang="ts">
import { computed, onMounted, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElButton, ElDatePicker, ElOption, ElSelect } from 'element-plus'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import TokenUsageRanking from '../components/TokenUsageRanking.vue'
import TokenUsageSummary from '../components/TokenUsageSummary.vue'
import { useProjectStore } from '@/modules/project/stores/project.store'
import { useTokenUsageStore } from '../stores/token-usage.store'
import type { TokenUsagePeriod, TokenUsageQuery } from '../api'

const route = useRoute()
const router = useRouter()
const usageStore = useTokenUsageStore()
const projectStore = useProjectStore()
const { response, errorMessage, isRefreshing } = storeToRefs(usageStore)
const period = shallowRef<TokenUsagePeriod>(parsePeriod(route.query.period))
const date = shallowRef(String(route.query.date || today()))
const projectId = shallowRef(String(route.query.projectId || ''))
const page = shallowRef(Number(route.query.page) || 1)
const initialLoading = computed(() => isRefreshing.value && !response.value)
const projects = computed(() => projectStore.projectState.filter((project) => !project.archived))

function today() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}

function parsePeriod(value: unknown): TokenUsagePeriod {
  return value === 'MONTH' || value === 'YEAR' ? value : 'DAY'
}

function query(): TokenUsageQuery {
  return { period: period.value, date: date.value, projectId: projectId.value || undefined, page: page.value, pageSize: 5 }
}

watch([period, date, projectId, page], () => {
  void router.replace({ query: {
    ...route.query,
    period: period.value,
    date: date.value,
    projectId: projectId.value || undefined,
    page: page.value > 1 ? String(page.value) : undefined,
  } })
  void usageStore.loadUsage(query())
}, { immediate: true })

onMounted(() => {
  if (!projectStore.projectState.length) void projectStore.loadProjects()
})

function selectPeriod(next: TokenUsagePeriod) {
  period.value = next
  page.value = 1
}

function selectProject(next?: string) {
  projectId.value = next || ''
  page.value = 1
}

function changePage(next: number) {
  page.value = next
}
</script>

<template>
  <div class="token-usage-page" data-testid="token-usage-page">
    <section class="page-heading">
      <div><p class="page-heading__eyebrow">AUDIT / TOKEN CONSUMPTION</p><h1>Token 排行榜</h1><p>按天、月、年查看当前用户在不同项目中的 Token 消耗。</p></div>
      <span class="page-heading__scope">时区：Asia/Shanghai · 仅统计，不做限额</span>
    </section>

    <section class="usage-toolbar" aria-label="Token 统计筛选">
      <div class="period-switch" role="group" aria-label="统计周期">
        <button v-for="item in [{ value: 'DAY', label: '日' }, { value: 'MONTH', label: '月' }, { value: 'YEAR', label: '年' }]" :key="item.value" :data-period="item.value" :aria-pressed="period === item.value" class="period-switch__item" :class="{ 'is-active': period === item.value }" type="button" @click="selectPeriod(item.value as TokenUsagePeriod)">{{ item.label }}</button>
      </div>
      <label class="usage-filter"><span>统计日期</span><ElDatePicker
        v-model="date"
        type="date"
        value-format="YYYY-MM-DD"
        :clearable="false"
        aria-label="统计日期"
        data-testid="token-usage-date"
      /></label>
      <label class="usage-filter usage-filter--project"><span>项目</span><ElSelect :model-value="projectId" clearable placeholder="全部项目" @update:model-value="selectProject"><ElOption value="" label="全部项目" /><ElOption v-for="project in projects" :key="project.id" :value="project.id" :label="project.name" /></ElSelect></label>
      <ElButton class="usage-refresh" :disabled="isRefreshing" :loading="isRefreshing" @click="usageStore.retry()">{{ isRefreshing ? '刷新中…' : '刷新' }}</ElButton>
    </section>

    <p v-if="errorMessage" class="usage-error" role="alert">{{ errorMessage }} <ElButton link type="primary" data-testid="token-usage-retry" @click="usageStore.retry()">重试</ElButton></p>
    <ListSkeleton v-if="initialLoading" variant="row" :count="4" />
    <template v-else-if="response">
      <p v-if="isRefreshing" class="usage-refreshing" role="status" aria-live="polite">正在刷新统计，当前结果仍保持可用…</p>
      <TokenUsageSummary :summary="response.currentUser" />
      <TokenUsageRanking :page="response.projects" @page-change="changePage" />
    </template>
    <div v-else class="usage-unavailable" role="status"><strong>暂时没有可展示的统计</strong><span>请刷新后重试。</span><ElButton type="primary" data-testid="token-usage-retry" @click="usageStore.retry()">重试</ElButton></div>
  </div>
</template>

<style scoped lang="scss">
.token-usage-page { display: grid; gap: 1.25rem; }
.page-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.page-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.page-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.55rem, 3.5vw, 2.1rem); letter-spacing: -0.07em; }
.page-heading p:last-child { margin: 0.7rem 0 0; color: var(--color-text-secondary); line-height: 1.6; }
.page-heading__scope { color: var(--color-text-muted); font-size: 0.68rem; }
.usage-toolbar { display: flex; align-items: end; gap: 0.75rem; padding: 0.85rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.period-switch { display: flex; padding: 0.2rem; border-radius: var(--radius-md); background: var(--color-surface-inset); }
.period-switch__item { min-width: 2.8rem; padding: 0.55rem 0.7rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.72rem; }
.period-switch__item:hover:not(.is-active) { color: var(--color-text-primary); }
.period-switch__item.is-active { background: var(--color-accent); box-shadow: 0 2px 8px color-mix(in srgb, var(--color-accent) 35%, transparent); color: var(--color-on-accent); font-weight: 800; }
.usage-filter { display: grid; flex: 0 0 10rem; gap: 0.35rem; color: var(--color-text-muted); font-size: 0.65rem; }
.usage-filter--project { flex: 1 1 14rem; }
.usage-filter :deep(.el-select__wrapper), .usage-filter :deep(.el-date-editor) { box-sizing: border-box; width: 100%; min-height: 2.4rem; border-radius: var(--radius-md); background: var(--color-surface-inset); box-shadow: 0 0 0 1px var(--color-border) inset; }
.usage-filter :deep(.el-date-editor .el-input__wrapper) { background: transparent; box-shadow: none; }
.usage-refresh { min-height: 2.4rem; }
.usage-error { margin: 0; padding: 0.7rem 0.85rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-md); background: var(--color-danger-soft); color: var(--color-danger); font-size: 0.72rem; }
.usage-error :deep(.el-button) { margin-left: 0.35rem; }
.usage-refreshing { margin: -0.5rem 0 0; color: var(--color-text-muted); font-size: 0.68rem; }
.usage-unavailable { display: grid; place-items: center; gap: 0.45rem; min-height: 18rem; border: 1px dashed var(--color-border-strong); border-radius: var(--radius-lg); color: var(--color-text-secondary); text-align: center; }
.usage-unavailable strong { color: var(--color-text-primary); }
.usage-unavailable span { font-size: 0.72rem; }
@media (max-width: 48rem) { .page-heading { align-items: stretch; flex-direction: column; } .usage-toolbar { align-items: stretch; flex-wrap: wrap; } .usage-filter, .usage-filter--project { flex: 1 1 calc(50% - 0.75rem); } .usage-refresh { flex: 1 1 100%; } }
@media (max-width: 25rem) { .usage-filter, .usage-filter--project { flex-basis: 100%; } }
</style>

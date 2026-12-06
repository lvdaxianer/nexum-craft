<script setup lang="ts">
import { ElPagination } from 'element-plus'
import type { PageResult } from '@/api/pagination'
import type { TokenUsageProjectRanking } from '../api'

interface Props {
  page: PageResult<TokenUsageProjectRanking>
}

const props = defineProps<Props>()
const emit = defineEmits<{ pageChange: [page: number] }>()

function format(value: number) {
  return new Intl.NumberFormat('zh-CN').format(value)
}
</script>

<template>
  <section class="ranking-panel" aria-label="项目 Token 排行榜">
    <header class="ranking-panel__header">
      <div>
        <p class="ranking-panel__eyebrow">PROJECT RANKING</p>
        <h2>项目消耗排行</h2>
      </div>
      <span class="ranking-panel__total">共 {{ props.page.total }} 个项目</span>
    </header>
    <div v-if="props.page.items.length" class="ranking-table">
      <div class="ranking-table__header"><span>排名 / 项目</span><span>总 Token</span><span>模型调用</span></div>
      <div v-for="item in props.page.items" :key="item.projectId" class="ranking-row">
        <div class="ranking-project"><strong class="ranking-project__rank">{{ String(item.rank).padStart(2, '0') }}</strong><span><strong>{{ item.projectName }}</strong><small>{{ format(item.promptTokens) }} 输入 · {{ format(item.completionTokens) }} 输出</small></span></div>
        <strong class="ranking-total">{{ format(item.totalTokens) }}</strong>
        <span class="ranking-calls">{{ format(item.modelCalls) }} 次</span>
      </div>
    </div>
    <div v-else class="ranking-empty" role="status"><strong>这个统计周期还没有 Token 消耗</strong><span>选择其他时间周期或清除项目筛选后再试。</span></div>
    <footer v-if="props.page.total" class="ranking-pagination"><span>第 {{ props.page.page }} 页 / 共 {{ props.page.totalPages }} 页</span><ElPagination :current-page="props.page.page" :page-size="props.page.pageSize" :total="props.page.total" layout="prev, pager, next" @current-change="(page: number) => emit('pageChange', page)" /></footer>
  </section>
</template>

<style scoped lang="scss">
.ranking-panel { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.ranking-panel__header { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding: 1.1rem 1.25rem; border-bottom: 1px solid var(--color-border); }
.ranking-panel__eyebrow { margin: 0 0 0.35rem; color: var(--color-accent); font-size: 0.63rem; font-weight: 800; letter-spacing: 0.12em; }
.ranking-panel h2 { margin: 0; color: var(--color-text-primary); font-size: 1.05rem; }
.ranking-panel__total { color: var(--color-text-muted); font-size: 0.68rem; }
.ranking-table__header, .ranking-row { display: grid; grid-template-columns: minmax(0, 1fr) 8rem 7rem; align-items: center; gap: 1rem; }
.ranking-table__header { padding: 0.7rem 1.25rem; color: var(--color-text-muted); font-size: 0.64rem; }
.ranking-row { padding: 0.8rem 1.25rem; border-top: 1px solid var(--color-fill); }
.ranking-project { display: flex; align-items: center; gap: 0.8rem; min-width: 0; }
.ranking-project > span { display: grid; gap: 0.25rem; min-width: 0; }
.ranking-project__rank { min-width: 2.1rem; color: var(--color-accent); font-size: 0.76rem; }
.ranking-project strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.78rem; text-overflow: ellipsis; white-space: nowrap; }
.ranking-project small, .ranking-calls { color: var(--color-text-muted); font-size: 0.66rem; }
.ranking-total { color: var(--color-text-primary); font-size: 0.86rem; }
.ranking-empty { display: grid; place-items: center; gap: 0.4rem; min-height: 12rem; padding: 1rem; color: var(--color-text-secondary); text-align: center; }
.ranking-empty strong { color: var(--color-text-primary); font-size: 0.82rem; }
.ranking-empty span { font-size: 0.7rem; }
.ranking-pagination { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.8rem 1.25rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.66rem; }
.ranking-pagination :deep(.el-pagination) { justify-content: flex-end; }
@media (max-width: 40rem) { .ranking-table__header { display: none; } .ranking-row { grid-template-columns: minmax(0, 1fr) auto; } .ranking-calls { display: none; } .ranking-pagination { align-items: stretch; flex-direction: column; } .ranking-pagination :deep(.el-pagination) { justify-content: flex-start; } }
</style>

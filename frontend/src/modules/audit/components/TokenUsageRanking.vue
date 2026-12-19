<script setup lang="ts">
import { computed } from 'vue'
import { ElPagination } from 'element-plus'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import type { PageResult } from '@/api/pagination'
import type { TokenUsageProjectRanking } from '../api'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  page: PageResult<TokenUsageProjectRanking>
}

const props = defineProps<Props>()
const emit = defineEmits<{ pageChange: [page: number] }>()

const maxTokens = computed(() => Math.max(...props.page.items.map((item) => item.totalTokens), 1))

function format(value: number) {
  return new Intl.NumberFormat('zh-CN').format(value)
}

function barWidth(item: TokenUsageProjectRanking) {
  return `${Math.max(Math.round((item.totalTokens / maxTokens.value) * 100), 4)}%`
}
</script>

<template>
  <section class="ranking-panel" :aria-label="t('au.rankingAria')">
    <header class="ranking-panel__header">
      <div>
        <p class="ranking-panel__eyebrow">PROJECT RANKING</p>
        <h2>{{ t('au.rankingTitle') }}</h2>
      </div>
      <span class="ranking-panel__total">{{ t('au.rankingTotal', { count: props.page.total }) }}</span>
    </header>
    <div v-if="props.page.items.length" class="ranking-table">
      <div class="ranking-table__header"><span>{{ t('au.colRankProject') }}</span><span>{{ t('au.colShare') }}</span><span>{{ t('au.colTotalTokens') }}</span><span>{{ t('au.colModelCalls') }}</span></div>
      <div v-for="item in props.page.items" :key="item.projectId" class="ranking-row">
        <div class="ranking-project">
          <strong class="ranking-project__rank" :class="{ 'is-top': item.rank <= 3 }">{{ String(item.rank).padStart(2, '0') }}</strong>
          <span><strong>{{ item.projectName }}</strong><small>{{ t('au.tokensInOut', { in: format(item.promptTokens), out: format(item.completionTokens) }) }}</small></span>
        </div>
        <span class="ranking-bar" aria-hidden="true"><i :style="{ width: barWidth(item) }" /></span>
        <strong class="ranking-total">{{ format(item.totalTokens) }}</strong>
        <span class="ranking-calls">{{ t('au.callsCount', { count: format(item.modelCalls) }) }}</span>
      </div>
    </div>
    <ListEmpty v-else :title="t('au.rankingEmpty')" :description="t('au.rankingEmptyDesc')" />
    <footer v-if="props.page.total" class="ranking-pagination"><span>{{ t('au.pageInfo', { page: props.page.page, totalPages: props.page.totalPages }) }}</span><ElPagination :current-page="props.page.page" :page-size="props.page.pageSize" :total="props.page.total" layout="prev, pager, next" @current-change="(page: number) => emit('pageChange', page)" /></footer>
  </section>
</template>

<style scoped lang="scss">
.ranking-panel { overflow: hidden; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.ranking-panel__header { display: flex; align-items: end; justify-content: space-between; gap: 1rem; padding: 1.1rem 1.25rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface-inset); }
.ranking-panel__eyebrow { margin: 0 0 0.35rem; color: var(--color-accent); font-size: 0.63rem; font-weight: 800; letter-spacing: 0.12em; }
.ranking-panel h2 { margin: 0; color: var(--color-text-primary); font-size: 1.05rem; }
.ranking-panel__total { color: var(--color-text-muted); font-size: 0.68rem; }
.ranking-panel :deep(.list-empty) { margin: 1.25rem; border: 0; }
.ranking-table__header, .ranking-row { display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(6rem, 0.8fr) 7rem 6rem; align-items: center; gap: 1rem; }
.ranking-table__header { padding: 0.7rem 1.25rem; color: var(--color-text-muted); font-size: 0.64rem; }
.ranking-row { padding: 0.85rem 1.25rem; border-top: 1px solid var(--color-fill); transition: background 140ms ease; }
.ranking-row:hover { background: var(--color-fill-subtle); }
.ranking-project { display: flex; align-items: center; gap: 0.8rem; min-width: 0; }
.ranking-project > span { display: grid; gap: 0.25rem; min-width: 0; }
.ranking-project__rank { display: grid; min-width: 2rem; height: 2rem; place-items: center; border-radius: var(--radius-sm); background: var(--color-fill); color: var(--color-text-muted); font-size: 0.72rem; }
.ranking-project__rank.is-top { background: var(--color-accent-soft); color: var(--color-accent); }
.ranking-project strong { overflow: hidden; color: var(--color-text-primary); font-size: 0.8rem; text-overflow: ellipsis; white-space: nowrap; }
.ranking-project small, .ranking-calls { color: var(--color-text-muted); font-size: 0.66rem; }
.ranking-bar { display: block; height: 0.5rem; overflow: hidden; border-radius: var(--radius-pill); background: var(--color-fill); }
.ranking-bar i { display: block; height: 100%; border-radius: inherit; background: linear-gradient(90deg, var(--color-accent), var(--color-accent-strong)); }
.ranking-total { color: var(--color-text-primary); font-size: 0.88rem; font-weight: 800; text-align: right; }
.ranking-calls { text-align: right; }
.ranking-pagination { display: flex; align-items: center; justify-content: space-between; gap: 1rem; padding: 0.8rem 1.25rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.66rem; }
.ranking-pagination :deep(.el-pagination) { justify-content: flex-end; }
@media (max-width: 40rem) { .ranking-table__header { display: none; } .ranking-row { grid-template-columns: minmax(0, 1fr) auto; } .ranking-bar, .ranking-calls { display: none; } .ranking-pagination { align-items: stretch; flex-direction: column; } .ranking-pagination :deep(.el-pagination) { justify-content: flex-start; } }
</style>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ProjectCard from '../components/ProjectCard.vue'
import ProjectDrawer from '../components/ProjectDrawer.vue'
import { useProjectStore } from '../stores/project.store'
import { ElButton, ElDropdown, ElDropdownItem, ElDropdownMenu, ElInput, ElPagination } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { useI18n } from '@/i18n'
import { DEFAULT_PROJECT_PAGE, DEFAULT_PROJECT_PAGE_SIZE } from '../api'

const { t } = useI18n()

const store = useProjectStore()
const { activeTotal, archivedTotal, isSummaryRefreshing, projectPage, projectState, summaryErrorMessage, summaryLoaded } = storeToRefs(store)
const route = useRoute()
const router = useRouter()

const drawerProjectId = shallowRef<string | null>(null)
const drawerTab = shallowRef<'workspaces' | 'members' | 'settings'>('workspaces')
const projectFilter = shallowRef<'active' | 'archived'>('active')
const keyword = shallowRef(readKeyword(route.query.like))
let requestedPage = readPage(route.query.page)

const hasKeyword = computed(() => Boolean(keyword.value))
const visibleProjects = computed(() => projectState.value)

/**
 * 从路由查询参数读取项目名称关键字。
 * @param value 路由查询参数值
 * @return 规范化后的关键字
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
function readKeyword(value: unknown): string {
  return typeof value === 'string' ? value.trim() : ''
}

function readPage(value: unknown): number {
  const page = Number(value)
  return Number.isInteger(page) && page > 0 ? page : DEFAULT_PROJECT_PAGE
}

/**
 * 将项目名称关键字同步到路由查询参数。
 * @param value 输入框关键字
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
let keywordSyncTimer: ReturnType<typeof setTimeout> | undefined

/**
 * 同步搜索关键字：本地筛选即时生效，路由 query 同步做 300ms 防抖，
 * 避免每个按键都触发一次路由替换。
 */
function syncKeywordQuery(value: string | number | undefined): void {
  const nextKeyword = typeof value === 'string' ? value.trim() : ''
  keyword.value = nextKeyword
  if (keywordSyncTimer) clearTimeout(keywordSyncTimer)
  keywordSyncTimer = setTimeout(() => {
    const nextQuery: Record<string, string | undefined> = { ...route.query, like: nextKeyword || undefined }
    if (route.query.page) nextQuery.page = undefined
    void router.replace({ query: nextQuery })
    void loadCurrentPage(DEFAULT_PROJECT_PAGE)
  }, 300)
}

function loadCurrentPage(page: number): Promise<boolean> {
  requestedPage = page
  return store.loadProjects({
    page,
    pageSize: DEFAULT_PROJECT_PAGE_SIZE,
    like: keyword.value,
    archived: projectFilter.value === 'archived',
  })
}

function switchProjectFilter(filter: 'active' | 'archived'): void {
  if (projectFilter.value === filter) return
  projectFilter.value = filter
  if (route.query.page) void router.replace({ query: { ...route.query, page: undefined } })
  void loadCurrentPage(DEFAULT_PROJECT_PAGE)
}

function handlePageChange(page: number): void {
  requestedPage = page
  void router.replace({ query: { ...route.query, page: page === DEFAULT_PROJECT_PAGE ? undefined : String(page) } })
  void loadCurrentPage(page)
}

function refreshCurrentPage(): void {
  void loadCurrentPage(projectPage.value.page || DEFAULT_PROJECT_PAGE)
}

/**
 * 仅重试项目页签汇总，不重新请求卡片列表。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function retryProjectSummary(): void {
  void store.loadProjectSummary()
}

onBeforeUnmount(() => {
  if (keywordSyncTimer) clearTimeout(keywordSyncTimer)
})

/**
 * 清除项目名称关键字筛选。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
function clearKeyword(): void {
  syncKeywordQuery('')
}

watch(() => route.query.like, (value) => {
  const nextKeyword = readKeyword(value)
  if (nextKeyword !== keyword.value) {
    keyword.value = nextKeyword
    void loadCurrentPage(DEFAULT_PROJECT_PAGE)
  }
})

watch(() => route.query.page, (value) => {
  const nextPage = readPage(value)
  if (nextPage !== requestedPage) {
    requestedPage = nextPage
    void loadCurrentPage(nextPage)
  }
})

onMounted(() => {
  void loadCurrentPage(requestedPage)
  void store.loadProjectSummary()
  const drawerTarget = typeof route.query.drawer === 'string' ? route.query.drawer : ''
  if (drawerTarget) {
    drawerProjectId.value = drawerTarget
    void router.replace({ query: { ...route.query, drawer: undefined } })
  }
})

function openDrawer(projectId: string, tab: 'workspaces' | 'members' | 'settings'): void {
  drawerProjectId.value = projectId
  drawerTab.value = tab
}

</script>

<template>
  <div class="project-list-page">
    <section class="page-heading">
      <div>
        <p class="page-heading__eyebrow">PROJECTS / SOURCE BOUNDARIES</p>
        <h1>{{ t('pj.listTitle') }}</h1>
        <p>{{ t('pj.listDesc') }}</p>
      </div>
      <RouterLink class="page-heading__action" to="/projects/new">{{ t('ws.newProject') }} <span aria-hidden="true">＋</span></RouterLink>
    </section>

    <section class="project-toolbar" :aria-label="t('pj.toolbarAria')">
      <span class="project-filter" role="tablist" :aria-label="t('pj.filterAria')">
        <button class="project-filter__item" :class="{ 'project-filter__item--on': projectFilter === 'active' }" type="button" data-testid="project-filter-active" @click="switchProjectFilter('active')">{{ t('pj.activeFilter') }} <strong>{{ summaryLoaded ? activeTotal : '…' }}</strong></button>
        <button class="project-filter__item" :class="{ 'project-filter__item--on': projectFilter === 'archived' }" type="button" data-testid="project-filter-archived" @click="switchProjectFilter('archived')">{{ t('pj.archivedFilter') }} <strong>{{ summaryLoaded ? archivedTotal : '…' }}</strong></button>
      </span>
      <ElInput
        class="project-search"
        data-testid="project-keyword-input"
        :model-value="keyword"
        :prefix-icon="Search"
        :aria-label="t('pj.searchByName')"
        clearable
        :placeholder="t('pj.searchByName')"
        @update:model-value="syncKeywordQuery"
      />
      <span class="project-toolbar__note">{{ t('pj.dataNote') }}</span>
      <ElButton class="project-toolbar__refresh" data-testid="project-refresh" :disabled="store.isRefreshing" @click="refreshCurrentPage">{{ store.isRefreshing ? t('common.refreshing') : t('common.refresh') }}<span v-if="store.isRefreshing" class="loading-dots" aria-hidden="true"><i></i><i></i><i></i></span></ElButton>
    </section>

    <p v-if="store.errorMessage" class="inline-error" role="alert">{{ store.errorMessage }} <ElButton link type="primary" @click="refreshCurrentPage">{{ t('common.retry') }}</ElButton></p>
    <p v-if="summaryErrorMessage" class="inline-error" data-testid="project-summary-error" role="alert">{{ summaryErrorMessage }} <ElButton link type="primary" data-testid="project-summary-retry" :disabled="isSummaryRefreshing" @click="retryProjectSummary">{{ isSummaryRefreshing ? t('common.refreshing') : t('common.retry') }}</ElButton></p>

    <ListSkeleton v-if="store.isRefreshing && !projectState.length" variant="card" />
    <section v-else-if="visibleProjects.length" class="project-grid" :aria-label="t('pj.projectsAria')">
      <ProjectCard v-for="project in visibleProjects" :key="project.id" :project-id="project.id" @open-drawer="openDrawer" />
    </section>
    <ListEmpty v-else-if="!store.errorMessage" :title="hasKeyword ? t('pj.noMatchTitle') : (projectFilter === 'archived' ? t('pj.noArchived') : t('pj.empty'))" :description="hasKeyword ? t('pj.noMatchDesc') : (projectFilter === 'archived' ? t('pj.noArchivedDesc') : t('pj.emptyDesc'))">
      <ElButton v-if="hasKeyword" link data-testid="project-keyword-clear" @click="clearKeyword">{{ t('common.clearFilters') }}</ElButton>
      <RouterLink v-else-if="projectFilter === 'active'" to="/projects/new">新建项目 <span aria-hidden="true">＋</span></RouterLink>
    </ListEmpty>

    <ElPagination
      v-if="projectPage.totalPages > 1"
      class="project-pagination"
      background
      hide-on-single-page
      layout="total, prev, pager, next"
      :current-page="projectPage.page"
      :page-size="projectPage.pageSize"
      :total="projectPage.total"
      @current-change="handlePageChange"
    />

    <ProjectDrawer
      v-if="drawerProjectId"
      :key="drawerProjectId"
      :project-id="drawerProjectId"
      :initial-tab="drawerTab"
      @close="drawerProjectId = null"
    />
  </div>
</template>

<style lang="scss" scoped>
.project-list-page {
  display: grid;
  gap: 1.25rem;
}

.page-heading {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 1rem;
}

.page-heading__eyebrow {
  margin: 0 0 0.6rem;
  color: var(--color-accent);
  font-size: 0.67rem;
  font-weight: 800;
  letter-spacing: 0.12em;
}

.page-heading h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: clamp(1.55rem, 3.5vw, 2.1rem);
  letter-spacing: -0.07em;
}

.page-heading p:last-child {
  margin: 0.7rem 0 0;
  color: var(--color-text-secondary);
  line-height: 1.6;
}

.page-heading__action {
  padding: 0.8rem 1rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.78rem;
  font-weight: 800;
  text-decoration: none;
}

.page-heading__actions {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex: 0 0 auto;
}

.page-heading__action:hover {
  background: var(--color-accent-soft-strong);
}

.project-toolbar {
  display: flex;
  align-items: center;
  gap: 0.75rem;
  padding-bottom: 0.8rem;
  border-bottom: 1px solid var(--color-border);
  color: var(--color-text-secondary);
  font-size: 0.78rem;
}

.project-toolbar__note { margin-left: auto; }

.project-filter {
  display: inline-flex;
  gap: 0.25rem;
  padding: 0.15rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
}

.project-filter__item {
  padding: 0.3rem 0.65rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 0.72rem;
  font-weight: 700;
}

.project-filter__item strong { font-weight: 800; }

.project-filter__item:hover:not(.project-filter__item--on) {
  color: var(--color-text-primary);
}

.project-filter__item--on {
  background: var(--color-accent);
  color: var(--color-on-accent);
  font-weight: 700;
}

.project-filter__item--on strong { color: var(--color-on-accent); }

.project-search {
  width: min(15rem, 30vw);
}

.project-search :deep(.el-input__wrapper) {
  min-height: 2.15rem;
  padding: 0 0.7rem;
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
  box-shadow: 0 0 0 1px var(--color-border) inset;
  transition: box-shadow 160ms ease;
}

.project-search :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--color-accent) inset, 0 0 0 3px var(--color-accent-soft);
}

.project-search :deep(.el-input__inner) {
  font-size: 0.74rem;
}

.project-search :deep(.el-input__prefix) {
  color: var(--color-text-muted);
}

.project-toolbar strong {
  color: var(--color-accent);
}

.project-toolbar__note {
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.project-toolbar__refresh,
.inline-error button {
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.7rem;
  font-weight: 800;
}

.project-toolbar__refresh:disabled { cursor: wait; opacity: 0.55; }

.inline-error {
  margin: 0;
  padding: 0.7rem 0.8rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.72rem;
}

.project-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 21.33rem), 1fr));
  gap: 1rem;
}

.project-pagination {
  justify-content: center;
  margin-top: 0.25rem;
}

@media (max-width: 40rem) {
  .page-heading {
    align-items: stretch;
    flex-direction: column;
  }

  .page-heading__action {
    text-align: center;
  }

  .project-toolbar__note {
    display: none;
  }

  .project-toolbar {
    align-items: center;
    flex-wrap: wrap;
    gap: 0.6rem;
  }

  .project-search {
    order: 3;
    flex-basis: 100%;
    min-width: 0;
  }

  .project-search__label {
    display: none;
  }

  .project-grid {
    grid-template-columns: 1fr;
  }

  .page-heading__actions {
    justify-content: stretch;
  }

  .page-heading__actions > * {
    flex: 1;
  }
}
</style>

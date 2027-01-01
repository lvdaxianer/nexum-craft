<script setup lang="ts">
import { computed, onBeforeUnmount, shallowRef, watch } from 'vue'
import { ClickOutside, ElDropdown, ElDropdownItem, ElDropdownMenu, ElMessage, ElMessageBox, ElPagination } from 'element-plus'
import ListEmpty from '@/components/feedback/ListEmpty.vue'
import ListSkeleton from '@/components/feedback/ListSkeleton.vue'
import type { SessionTagRecord } from '../quick-session-api'
import { useSessionStore } from '../stores/session.store'
import { useI18n } from '@/i18n'
import { notifyError } from '@/utils/notify'

const { t } = useI18n()

interface Props {
  activeSessionId: string
  archived: boolean
  searchQuery: string
  hasFilters: boolean
  createPending: boolean
  selectedTagId?: string
}

const props = withDefaults(defineProps<Props>(), { selectedTagId: '' })
const emit = defineEmits<{
  select: [sessionId: string]
  search: [query: string]
  create: []
  archive: [sessionId: string]
  'batch-archive': [sessionIds: string[]]
  restore: [sessionId: string]
  delete: [sessionId: string]
  'batch-delete': [sessionIds: string[]]
  fork: [sessionId: string]
  rename: [sessionId: string, title: string]
  'clear-filters': []
  'clear-tag': []
  'page-change': [page: number]
}>()
const vClickOutside = ClickOutside
const sessionStore = useSessionStore()
const searchInput = shallowRef(props.searchQuery)
const tagMenuSessionId = shallowRef('')
const selectionMode = shallowRef(false)
const selectedIds = shallowRef<string[]>([])
let tagMenuHideTimer: ReturnType<typeof setTimeout> | undefined

const emptyTitle = computed(() => t(props.archived ? 'session.emptyArchived' : 'session.emptyActive'))
const emptyDescription = computed(() => t(props.archived ? 'session.emptyArchivedDesc' : 'session.emptyActiveDesc'))
const selectedTag = computed(() => sessionStore.tags.find((tag) => tag.id === props.selectedTagId))
const selectedCount = computed(() => selectedIds.value.length)
const allSelected = computed(() => sessionStore.items.length > 0 && sessionStore.items.every((session) => selectedIds.value.includes(session.id)))

function handleSessionCommand(sessionId: string, command: string): void {
  const session = sessionStore.getSessionById(sessionId)
  if (!session) return
  if (command === 'rename') void renameSession(session.id, session.title)
  else if (command === 'fork') void forkSession(session.id)
  else if (command === 'tags') toggleTagMenu(session.id)
  else if (command === 'archive') void confirmArchive(session.id)
  else if (command === 'restore') emit('restore', session.id)
  else if (command === 'delete') void confirmDeleteSession(session.id)
}

function tagChipStyle(tag: SessionTagRecord): Record<string, string> {
  const color = tag.color || 'var(--color-text-secondary)'
  return {
    color,
    backgroundColor: `color-mix(in srgb, ${color} 12%, transparent)`,
  }
}

watch(() => props.searchQuery, (value) => {
  searchInput.value = value
})

/**
 * 列表刷新后清理已不存在的选中项。
 */
watch(() => sessionStore.items, (items) => {
  const alive = items.map((session) => session.id)
  const next = selectedIds.value.filter((id) => alive.includes(id))
  if (next.length !== selectedIds.value.length) selectedIds.value = next
})

/**
 * 进入或退出归档会话的多选模式。
 * @return 无返回值
 */
function toggleSelectionMode(): void {
  selectionMode.value = !selectionMode.value
  selectedIds.value = []
}

watch(() => props.archived, () => {
  selectionMode.value = false
  selectedIds.value = []
})

/**
 * 切换单个当前页会话的选中状态。
 * @param id 会话标识
 * @return 无返回值
 */
function toggleSelectSession(id: string): void {
  selectedIds.value = selectedIds.value.includes(id)
    ? selectedIds.value.filter((item) => item !== id)
    : [...selectedIds.value, id]
}

/**
 * 全选或取消全选当前页的会话。
 * @return 无返回值
 */
function toggleSelectAll(): void {
  selectedIds.value = allSelected.value ? [] : sessionStore.items.map((session) => session.id)
}

/**
 * 请求永久删除前的确认弹框。
 * @param id 会话标识
 * @return 无返回值
 */
async function confirmDeleteSession(id: string): Promise<void> {
  try {
    await ElMessageBox.confirm(t('session.deleteDesc'), t('session.deleteTitle'), {
      type: 'warning', confirmButtonText: t('session.deleteConfirm'), cancelButtonText: t('session.cancel'), confirmButtonClass: 'el-button--danger',
    })
    emit('delete', id)
  } catch {
    // 用户取消确认时保持当前列表。
  }
}

/**
 * 确认后批量永久删除选中的归档会话。
 * @return 无返回值
 */
async function confirmBatchDelete(): Promise<void> {
  const ids = [...selectedIds.value]
  if (!ids.length) return
  try {
    await ElMessageBox.confirm(t('session.batchDeleteConfirm', { count: ids.length }), t('session.deleteTitle'), {
      type: 'warning', confirmButtonText: t('session.deleteConfirm'), cancelButtonText: t('session.cancel'), confirmButtonClass: 'el-button--danger',
    })
  } catch {
    return
  }
  emit('batch-delete', ids)
}

/**
 * 确认后批量归档选中的活动会话。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
async function confirmBatchArchive(): Promise<void> {
  const ids = [...selectedIds.value]
  if (!ids.length) return
  try {
    await ElMessageBox.confirm(t('session.batchArchiveConfirm', { count: ids.length }), t('session.archiveConfirmTitle'), {
      type: 'warning', confirmButtonText: t('session.archive'), cancelButtonText: t('session.cancel'),
    })
  } catch {
    return
  }
  emit('batch-archive', ids)
}

/**
 * 重新加载当前列表查询。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function retryList(): void {
  void sessionStore.loadSessions()
}

/**
 * 提交搜索条件并重置到第一页。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function submitSearch(): void {
  emit('search', searchInput.value.trim())
}

/**
 * 打开或关闭指定会话的标签管理菜单。
 * @param sessionId 会话标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function toggleTagMenu(sessionId: string): void {
  cancelTagMenuHide()
  tagMenuSessionId.value = tagMenuSessionId.value === sessionId ? '' : sessionId
}

/**
 * 关闭会话标签菜单并清理延迟隐藏计时器。
 * @return 无返回值
 */
function closeTagMenu(): void {
  cancelTagMenuHide()
  tagMenuSessionId.value = ''
}

/**
 * 鼠标移出会话行及其标签菜单后延迟关闭，避免移向菜单途中误关。
 * @return 无返回值
 */
function scheduleTagMenuHide(): void {
  cancelTagMenuHide()
  if (!tagMenuSessionId.value) return
  tagMenuHideTimer = setTimeout(() => { tagMenuSessionId.value = '' }, 180)
}

/**
 * 取消标签菜单的延迟隐藏。
 * @return 无返回值
 */
function cancelTagMenuHide(): void {
  if (tagMenuHideTimer) clearTimeout(tagMenuHideTimer)
  tagMenuHideTimer = undefined
}

function handleTagMenuKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') closeTagMenu()
}

watch(tagMenuSessionId, (sessionId) => {
  cancelTagMenuHide()
  if (sessionId) document.addEventListener('keydown', handleTagMenuKeydown)
  else document.removeEventListener('keydown', handleTagMenuKeydown)
})
watch(() => props.activeSessionId, closeTagMenu)

onBeforeUnmount(() => {
  cancelTagMenuHide()
  document.removeEventListener('keydown', handleTagMenuKeydown)
})

/**
 * 判断标签是否已绑定到会话。
 * @param sessionId 会话标识
 * @param tagId 标签标识
 * @return 是否已绑定
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function isTagAttached(sessionId: string, tagId: string): boolean {
  return Boolean(sessionStore.getSessionById(sessionId)?.tags.some((tag) => tag.id === tagId))
}

/**
 * 添加或移除会话标签，并在失败时保留当前上下文。
 * @param sessionId 会话标识
 * @param tagId 标签标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function toggleSessionTag(sessionId: string, tagId: string): Promise<void> {
  try {
    if (isTagAttached(sessionId, tagId)) await sessionStore.detachTag(sessionId, tagId)
    else await sessionStore.attachTag(sessionId, tagId)
  } catch (error) {
    if (error instanceof Error) notifyError(error.message)
  }
}

/**
 * 请求归档前的确认。
 * @param id 会话标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function confirmArchive(id: string): Promise<void> {
  try {
    await ElMessageBox.confirm(t('session.archiveConfirmDesc'), t('session.archiveConfirmTitle'), {
      type: 'warning', confirmButtonText: t('session.archive'), cancelButtonText: t('session.cancel'),
    })
    emit('archive', id)
  } catch {
    // 用户取消确认时保持当前列表。
  }
}

/**
 * Fork 会话并复制完整上下文。
 * @param id 会话标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function forkSession(id: string): Promise<void> {
  emit('fork', id)
}

/**
 * 手动修改会话名称，手动名称将覆盖自动命名。
 * @param id 会话标识
 * @param title 当前标题
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function renameSession(id: string, title: string): Promise<void> {
  try {
    const result = await ElMessageBox.prompt(t('session.renameDesc'), t('session.renameTitle'), {
      confirmButtonText: t('session.save'), cancelButtonText: t('session.cancel'), inputValue: title,
      inputValidator: (value) => value.trim() ? true : t('session.nameRequired'),
    })
    emit('rename', id, result.value.trim())
  } catch (error) {
    if (error instanceof Error) notifyError(error.message)
  }
}
</script>

<template>
  <section class="session-list-pane" data-testid="session-list-pane" :aria-label="t('session.listAria')" :aria-busy="sessionStore.loading">
    <header class="session-list-pane__header">
      <div class="session-list-pane__heading">
        <div>
          <span class="eyebrow">SESSIONS</span>
          <h1>{{ props.archived ? t('session.titleArchived') : t('session.titleActive') }}</h1>
        </div>
        <div class="session-list-pane__heading-actions">
          <button v-if="!props.archived" class="create-button" data-testid="create-session" type="button" :disabled="props.createPending" @click="emit('create')">{{ props.createPending ? t('session.creating') : t('session.createNew') }}</button>
          <button
          class="create-button session-select-toggle"
          :class="{ 'is-active': selectionMode }"
          type="button"
          data-testid="toggle-selection-mode"
          @click="toggleSelectionMode"
          >{{ selectionMode ? t('session.doneSelect') : t('session.selectMode') }}</button>
        </div>
      </div>
      <button v-if="selectedTag" class="active-tag-chip" type="button" :style="tagChipStyle(selectedTag)" :aria-label="t('session.tagsOf', { title: selectedTag.name })" data-testid="active-tag-chip" @click="emit('clear-tag')">
        <span :style="{ backgroundColor: selectedTag.color || 'var(--color-text-secondary)' }" aria-hidden="true"></span>
        <span>{{ selectedTag.name }}</span>
        <span aria-hidden="true">×</span>
      </button>
    </header>

    <form class="session-search" role="search" @submit.prevent="submitSearch">
      <span aria-hidden="true">⌕</span>
      <input v-model="searchInput" :aria-label="t('session.searchAria')" :placeholder="t('session.searchPlaceholder')" @change="submitSearch">
      <button v-if="searchInput" type="button" :aria-label="t('session.clearSearchAria')" @click="searchInput = ''; submitSearch()">×</button>
    </form>

    <div class="session-list-pane__body">
      <ListSkeleton v-if="sessionStore.loading && !sessionStore.items.length" variant="row" :count="5" />
      <div v-else-if="!sessionStore.items.length && sessionStore.errorMessage" class="session-list-pane__error" role="alert">
        <strong>{{ t('session.listLoadFailed') }}</strong>
        <span>{{ sessionStore.errorMessage }}</span>
        <button type="button" @click="retryList">{{ t('session.reload') }}</button>
      </div>
      <ListEmpty v-else-if="!sessionStore.items.length" :title="props.hasFilters ? t('session.noMatch') : emptyTitle" :description="props.hasFilters ? t('session.noMatchHint') : emptyDescription">
        <button v-if="props.hasFilters" data-testid="clear-filters" type="button" @click="emit('clear-filters')">{{ t('common.clearFilters') }}</button>
        <button v-else-if="!props.archived" type="button" @click="emit('create')">{{ t('session.createFirst') }}</button>
      </ListEmpty>
      <template v-else>
        <div v-if="sessionStore.errorMessage" class="session-list-pane__stale-error" role="status" aria-live="polite">
          <span>{{ sessionStore.errorMessage }}</span>
          <button type="button" @click="retryList">{{ t('session.reload') }}</button>
        </div>
        <nav class="session-list" :aria-label="t('session.navAria')">
        <article
          v-for="session in sessionStore.items"
          :key="session.id"
          class="session-row"
          :class="{ 'is-active': props.activeSessionId === session.id }"
          :data-session-id="session.id"
          @mouseenter="cancelTagMenuHide"
          @mouseleave="scheduleTagMenuHide"
        >
          <input
            v-if="selectionMode"
            class="session-row__checkbox"
            type="checkbox"
            :checked="selectedIds.includes(session.id)"
            :data-testid="`select-session-${session.id}`"
            :aria-label="t('session.selectSessionAria', { title: session.title })"
            @click.stop
            @change="toggleSelectSession(session.id)"
          >
          <button class="session-row__select" type="button" @click="selectionMode ? toggleSelectSession(session.id) : emit('select', session.id)">
            <span class="session-row__status" :class="`is-${session.status.toLowerCase()}`"></span>
            <span class="session-row__body">
              <strong>{{ session.title }}</strong>
              <span>{{ session.messageSummary || t('session.noMessages') }}</span>
              <span v-if="session.tags.length" class="session-row__tags">
                <small v-for="tag in session.tags" :key="tag.id" :style="tagChipStyle(tag)">{{ tag.name }}</small>
              </span>
            </span>
          </button>
          <div v-if="!selectionMode" class="session-row__actions" :class="{ 'is-menu-open': tagMenuSessionId === session.id }">
            <ElDropdown trigger="click" placement="bottom-end" @command="(command: string) => handleSessionCommand(session.id, command)">
              <button
                class="session-row__more"
                type="button"
                :disabled="sessionStore.pendingActions[session.id]"
                :aria-label="t('session.moreActionsAria', { title: session.title })"
                :data-testid="`session-menu-${session.id}`"
                @click.stop
              >⋯</button>
              <template #dropdown>
                <ElDropdownMenu>
                  <template v-if="!props.archived">
                    <ElDropdownItem command="rename"><span class="session-menu-icon" aria-hidden="true">✎</span>{{ t('session.menuRename') }}</ElDropdownItem>
                    <ElDropdownItem command="fork"><span class="session-menu-icon" aria-hidden="true">⑂</span>{{ t('session.menuFork') }}</ElDropdownItem>
                    <ElDropdownItem command="tags"><span class="session-menu-icon" aria-hidden="true">#</span>{{ t('session.menuTags') }}</ElDropdownItem>
                    <ElDropdownItem divided command="archive" class="session-menu-danger"><span class="session-menu-icon" aria-hidden="true">□</span>{{ t('session.menuArchive') }}</ElDropdownItem>
                  </template>
                  <ElDropdownItem v-else command="restore"><span class="session-menu-icon" aria-hidden="true">↗</span>{{ t('session.menuRestore') }}</ElDropdownItem>
                  <ElDropdownItem v-if="props.archived" divided command="delete" class="session-menu-danger"><span class="session-menu-icon" aria-hidden="true">×</span>{{ t('session.menuDelete') }}</ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
          </div>
          <div v-if="tagMenuSessionId === session.id" v-click-outside="closeTagMenu" class="session-tags-menu" role="menu" :aria-label="t('session.tagsOf', { title: session.title })" @click.stop>
            <strong>{{ t('session.tagsMenuTitle') }}</strong>
            <button
              v-for="tag in sessionStore.tags"
              :key="tag.id"
              type="button"
              :data-testid="`toggle-tag-${session.id}-${tag.id}`"
              :class="{ 'is-attached': isTagAttached(session.id, tag.id) }"
              :disabled="sessionStore.pendingActions[`${session.id}:tag:${tag.id}`]"
              @click="toggleSessionTag(session.id, tag.id)"
            >
              <span class="tag-filter__dot" :style="{ backgroundColor: tag.color }"></span>
              <span>{{ tag.name }}</span>
              <span class="session-tags-menu__mark">{{ isTagAttached(session.id, tag.id) ? '✓' : '+' }}</span>
            </button>
            <span v-if="!sessionStore.tags.length" class="session-tags-menu__empty">{{ t('session.createTagFirst') }}</span>
          </div>
        </article>
        </nav>
      </template>
    </div>

    <div v-if="selectionMode" class="session-batch-bar" :data-testid="props.archived ? 'batch-delete-bar' : 'batch-archive-bar'" :aria-busy="sessionStore.pendingActions[props.archived ? 'batch:delete' : 'batch:archive'] || false">
      <label class="session-batch-bar__select-all">
        <input type="checkbox" :checked="allSelected" :aria-label="t('session.selectAll')" data-testid="select-all-sessions" @change="toggleSelectAll">
        <span>{{ t('session.selectAll') }}</span>
      </label>
      <span class="session-batch-bar__count">{{ t('session.selectedCount', { count: selectedCount }) }}</span>
      <button class="session-batch-bar__cancel" type="button" @click="toggleSelectionMode">{{ t('session.doneSelect') }}</button>
      <button
        class="session-batch-bar__delete"
        :class="{ 'session-batch-bar__archive': !props.archived }"
        type="button"
        :disabled="!selectedCount || sessionStore.pendingActions[props.archived ? 'batch:delete' : 'batch:archive']"
        :data-testid="props.archived ? 'batch-delete' : 'batch-archive'"
        @click="props.archived ? confirmBatchDelete() : confirmBatchArchive()"
      >
        {{ props.archived ? t('session.batchDelete', { count: selectedCount }) : t('session.batchArchive', { count: selectedCount }) }}
      </button>
    </div>

    <footer v-if="sessionStore.listState.totalPages > 1" class="session-list-pane__pagination">
      <span>{{ t('session.totalCount', { total: sessionStore.listState.total }) }}</span>
      <ElPagination
        small
        layout="prev, pager, next"
        :current-page="sessionStore.listState.page"
        :page-size="sessionStore.listState.pageSize"
        :total="sessionStore.listState.total"
        @current-change="(page: number) => emit('page-change', page)"
      />
    </footer>

  </section>
</template>

<style lang="scss" scoped>
.session-list-pane {
  display: flex;
  min-width: 0;
  flex-direction: column;
  background: var(--color-surface);
}

.session-list-pane__header {
  display: flex;
  box-sizing: border-box;
  height: 4.75rem;
  min-height: 4.75rem;
  flex-direction: column;
  justify-content: center;
  gap: 0.35rem;
  padding: 0.35rem 0.95rem;
  border-bottom: 1px solid var(--color-border);
}

.session-list-pane__heading {
  display: flex;
  width: 100%;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.session-list-pane__heading-actions {
  display: flex;
  align-items: center;
  gap: 0.35rem;
}

.eyebrow {
  display: block;
  color: var(--color-accent);
  font-size: 0.58rem;
  line-height: 1.2;
  font-weight: 900;
  letter-spacing: 0.14em;
}

h1 {
  margin: 0.18rem 0 0;
  color: var(--color-text-primary);
  font-size: 1.12rem;
  line-height: 1.2;
  letter-spacing: -0.01em;
}

.active-tag-chip {
  display: inline-flex;
  width: fit-content;
  max-width: 100%;
  align-items: center;
  gap: 0.38rem;
  padding: 0.25rem 0.5rem;
  border: 0;
  border-radius: var(--radius-pill);
  cursor: pointer;
  font: inherit;
  font-size: 0.66rem;
  line-height: 1.2;
  font-weight: 700;
}

.active-tag-chip > span:first-child {
  width: 0.45rem;
  height: 0.45rem;
  flex: 0 0 auto;
  border-radius: 50%;
}

.active-tag-chip > span:nth-child(2) {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.create-button {
  flex: 0 0 auto;
  padding: 0.48rem 0.6rem;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--color-accent);
  color: var(--color-on-accent);
  cursor: pointer;
  font: inherit;
  font-size: 0.7rem;
  font-weight: 800;
  white-space: nowrap;
}

.create-button:hover { background: var(--color-accent-strong); }
.create-button:disabled { cursor: wait; opacity: 0.65; }

.session-search {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  margin: 0.7rem 0.85rem 0.35rem;
  padding: 0.45rem 0.6rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
  color: var(--color-text-muted);
}

.session-search:focus-within { border-color: var(--color-accent-line); background: var(--color-surface); box-shadow: 0 0 0 3px var(--color-accent-soft); }

.session-search input {
  min-width: 0;
  flex: 1;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--color-text-primary);
  font: inherit;
  font-size: 0.74rem;
}

.session-search button,
.session-row__actions button {
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
}

.session-list-pane__body {
  display: flex;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  overflow: auto;
  padding: 0.35rem 0.6rem 0.8rem;
}

.session-list-pane__body > :deep(.list-empty) {
  flex: 1;
  align-content: center;
}

.session-list { display: grid; gap: 0.25rem; }

.session-row {
  position: relative;
  display: flex;
  align-items: stretch;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
}

.session-row:hover,
.session-row.is-active {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
}

.session-row__select {
  display: flex;
  min-width: 0;
  flex: 1;
  align-items: flex-start;
  gap: 0.5rem;
  padding: 0.62rem 0.45rem 0.62rem 0.5rem;
  border: 0;
  background: transparent;
  color: inherit;
  cursor: pointer;
  font: inherit;
  text-align: left;
}

.session-row__status {
  width: 0.42rem;
  height: 0.42rem;
  flex: 0 0 auto;
  margin-top: 0.32rem;
  border-radius: 50%;
  background: var(--color-accent-strong);
}

.session-row__status.is-archived { background: var(--color-text-muted); }

.session-row__body {
  display: grid;
  min-width: 0;
  gap: 0.2rem;
}

.session-row__body strong,
.session-row__body > span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.session-row__body strong { color: var(--color-text-primary); font-size: 0.78rem; }
.session-row__body > span { color: var(--color-text-muted); font-size: 0.66rem; }
.session-row__tags { display: flex; flex-wrap: wrap; gap: 0.25rem; }
.session-row__tags small { padding: 0.05rem 0.32rem; border-radius: var(--radius-sm); font-size: 0.58rem; font-weight: 650; }

.session-tags-menu {
  position: absolute;
  z-index: 2;
  right: 0.35rem;
  top: calc(100% - 0.15rem);
  display: grid;
  min-width: 10.5rem;
  gap: 0.25rem;
  padding: 0.5rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel);
}

.session-tags-menu > strong {
  padding: 0.2rem 0.35rem;
  color: var(--color-text-muted);
  font-size: 0.66rem;
}

.session-tags-menu button {
  display: flex;
  align-items: center;
  gap: 0.45rem;
  padding: 0.4rem 0.35rem;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-secondary);
  cursor: pointer;
  font: inherit;
  font-size: 0.7rem;
  text-align: left;
}

.session-tags-menu button:hover,
.session-tags-menu button.is-attached { background: var(--color-accent-soft); color: var(--color-text-primary); }
.session-tags-menu button:disabled { cursor: wait; opacity: 0.55; }
.session-tags-menu .tag-filter__dot { width: 0.5rem; height: 0.5rem; flex: 0 0 auto; border-radius: 50%; }
.session-tags-menu__mark { margin-left: auto; color: var(--color-accent); font-weight: 800; }
.session-tags-menu__empty { padding: 0.35rem; color: var(--color-text-muted); font-size: 0.68rem; }

.session-row__actions {
  position: absolute;
  z-index: 1;
  top: 0.45rem;
  right: 0.35rem;
  opacity: 0;
  transition: opacity 140ms ease;
}

.session-row:hover .session-row__actions,
.session-row:focus-within .session-row__actions,
.session-row__actions.is-menu-open { opacity: 1; }

.session-row__more {
  display: grid;
  width: 1.7rem;
  height: 1.7rem;
  place-items: center;
  padding: 0 0 0.35rem;
  border: 1px solid transparent;
  border-radius: var(--radius-sm);
  background: var(--color-surface-raised);
  box-shadow: 0 0.2rem 0.5rem rgba(20, 32, 24, 0.08);
  color: var(--color-text-secondary);
  cursor: pointer;
  font: inherit;
  font-size: 1rem;
  font-weight: 800;
  letter-spacing: 0.06em;
}

.session-row__more:hover,
.session-row__more:focus-visible {
  border-color: var(--color-accent-line);
  background: var(--color-surface);
  color: var(--color-accent);
  outline: 0;
}

.session-row__more:disabled { cursor: wait; opacity: 0.45; }

.session-select-toggle.is-active { background: var(--color-accent-soft); color: var(--color-accent); }

.session-row__checkbox {
  width: 0.95rem;
  height: 0.95rem;
  flex: 0 0 auto;
  margin: 0.72rem 0 0 0.55rem;
  accent-color: var(--color-accent);
  cursor: pointer;
}

.session-batch-bar {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  padding: 0.55rem 0.85rem;
  border-top: 1px solid var(--color-border);
  background: var(--color-surface);
}

.session-batch-bar__select-all {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.7rem;
}

.session-batch-bar__select-all input { accent-color: var(--color-accent); cursor: pointer; }

.session-batch-bar__count { min-width: 0; flex: 1; color: var(--color-text-muted); font-size: 0.68rem; }

.session-batch-bar button {
  padding: 0.42rem 0.65rem;
  border: 0;
  border-radius: var(--radius-md);
  cursor: pointer;
  font: inherit;
  font-size: 0.7rem;
  font-weight: 750;
  white-space: nowrap;
}

.session-batch-bar__cancel { background: transparent; color: var(--color-text-secondary); }

.session-batch-bar__cancel:hover { background: var(--color-surface-inset); color: var(--color-text-primary); }

.session-batch-bar__delete { background: var(--color-danger); color: #fff; }

.session-batch-bar__delete:hover:not(:disabled) { filter: brightness(1.06); }

.session-batch-bar__delete:disabled { cursor: not-allowed; opacity: 0.5; }

.session-batch-bar__archive { background: var(--color-accent); }

.session-list-pane__pagination {
  display: grid;
  gap: 0.35rem;
  padding: 0.6rem 0.85rem;
  border-top: 1px solid var(--color-border);
  color: var(--color-text-muted);
  font-size: 0.64rem;
}

.session-list-pane__pagination :deep(.el-pagination) {
  justify-content: center;
  --el-pagination-font-size: 0.68rem;
  --el-pagination-button-width: 1.65rem;
  --el-pagination-button-height: 1.65rem;
}

.session-list-pane__error {
  display: grid;
  gap: 0.5rem;
  padding: 1.5rem 1rem;
  color: var(--color-danger);
  font-size: 0.76rem;
}

.session-list-pane__error span { color: var(--color-text-secondary); }
.session-list-pane__error button { width: fit-content; padding: 0.4rem 0.6rem; border: 1px solid var(--color-danger-line); border-radius: var(--radius-sm); background: var(--color-danger-soft); color: var(--color-danger); cursor: pointer; font: inherit; }

.session-list-pane__stale-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.6rem;
  margin: 0 0.15rem 0.35rem;
  padding: 0.35rem 0.5rem;
  border: 1px solid var(--color-danger-line);
  border-radius: var(--radius-sm);
  background: var(--color-danger-soft);
  color: var(--color-danger);
  font-size: 0.66rem;
}

.session-list-pane__stale-error span { overflow: hidden; color: var(--color-text-secondary); text-overflow: ellipsis; white-space: nowrap; }
.session-list-pane__stale-error button { flex: 0 0 auto; border: 0; background: transparent; color: var(--color-danger); cursor: pointer; font: inherit; font-weight: 750; }

@media (max-width: 56rem) {
  .session-list-pane__header { padding-inline: 0.85rem; }
  .session-search { margin-inline: 0.75rem; }
}
</style>

<style lang="scss">
.el-dropdown-menu__item .session-menu-icon {
  display: inline-grid;
  width: 1rem;
  margin-right: 0.35rem;
  place-items: center;
  font-weight: 800;
}

.el-dropdown-menu__item.session-menu-danger {
  color: var(--color-danger);
}

.el-dropdown-menu__item.session-menu-danger:not(.is-disabled):hover,
.el-dropdown-menu__item.session-menu-danger:not(.is-disabled):focus {
  background-color: var(--color-danger-soft);
  color: var(--color-danger);
}
</style>

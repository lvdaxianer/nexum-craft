<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { computed, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SessionChatPane from '../components/SessionChatPane.vue'
import SessionListPane from '../components/SessionListPane.vue'
import SessionTagRail from '../components/SessionTagRail.vue'
import SessionShareLinksDrawer from '../components/SessionShareLinksDrawer.vue'
import type { ArticleShareScope } from '../article-share-api'
import type { BatchSessionActionResult, QuickSessionListQuery } from '../quick-session-api'
import { useSessionStore } from '../stores/session.store'
import { useMarketplaceStore } from '@/modules/marketplace/stores/marketplace.store'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { useI18n } from '@/i18n'
import { notifyError } from '@/utils/notify'
import { reloadCurrentPage } from '@/utils/browser'
import { usePageReloadScheduler } from '../use-page-reload'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const sessionStore = useSessionStore()
const marketplaceStore = useMarketplaceStore()
const authStore = useAuthStore()
const creating = shallowRef(false)
const sessionReloadToken = shallowRef(0)
type MobilePane = 'tags' | 'list' | 'chat'
const mobilePane = shallowRef<MobilePane>('list')
const shareDrawerOpen = shallowRef(false)
const { scheduleReload: scheduleSkillSyncReload, cancelScheduledReload: cancelSkillSyncReload } = usePageReloadScheduler()
const personalSkillVersionQueryState = shallowRef<{ status: 'idle' | 'pending' | 'success' | 'error'; error: string }>({ status: 'idle', error: '' })
let personalSkillVersionQuerySerial = 0

const archived = computed(() => route.name === 'session-archive')
const selectedTagId = computed(() => String(route.query.tag ?? ''))
const searchQuery = computed(() => String(route.query.q ?? ''))
const hasFilters = computed(() => Boolean(selectedTagId.value || searchQuery.value))
const activeSessionId = computed(() => String(route.query.session ?? sessionStore.items[0]?.id ?? ''))
const personalSkillSyncState = computed(() => activeSessionId.value
  ? sessionStore.personalSkillSyncStateFor(activeSessionId.value)
  : { status: 'idle' as const, fingerprint: '', error: '' })
const currentPersonalSkillVersion = computed(() => authStore.currentUser?.personalSkillVersion
  ?? marketplaceStore.personalSkillVersion
  ?? 0)
const activeSession = computed(() => activeSessionId.value
  ? sessionStore.getSessionById(activeSessionId.value)
  : undefined)
const shareScope = computed<ArticleShareScope | null>(() => activeSessionId.value
  ? { type: 'quick', id: activeSessionId.value }
  : null)
const personalSkillVersionMismatch = computed(() => Boolean(
  activeSession.value
  && personalSkillVersionQueryState.value.status === 'success'
  && currentPersonalSkillVersion.value > 0
  && (activeSession.value.personalSkillVersion == null
    || activeSession.value.personalSkillVersion !== currentPersonalSkillVersion.value)
  && !(personalSkillSyncState.value.status === 'success'
    && personalSkillSyncState.value.skillVersion === currentPersonalSkillVersion.value),
))
const page = computed(() => Math.max(1, Number(route.query.page ?? 1) || 1))
const isPersonalSkillSyncError = computed(() => personalSkillVersionQueryState.value.status === 'error' || personalSkillSyncState.value.status === 'error')
const showPersonalSkillSync = computed(() => Boolean(
  activeSessionId.value
  && !archived.value
  && (isPersonalSkillSyncError.value
    || personalSkillVersionMismatch.value
    || personalSkillSyncState.value.status === 'pending'
    || personalSkillSyncState.value.status === 'success'),
))

/**
 * 从路由查询参数生成可复用的会话列表查询。
 * @return 会话列表查询
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function currentListQuery(): QuickSessionListQuery {
  return {
    page: page.value,
    query: searchQuery.value || undefined,
    tagId: selectedTagId.value || undefined,
    status: archived.value ? 'ARCHIVED' : 'ACTIVE',
  }
}

/**
 * 将筛选状态写回 URL，保证刷新与前进后退可以恢复页面。
 * @param next 要更新的查询参数
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function updateQuery(next: Record<string, string | undefined>): void {
  const query = { ...route.query, ...next }
  Object.keys(query).forEach((key) => {
    if (query[key] === undefined || query[key] === '') delete query[key]
  })
  void router.push({ name: archived.value ? 'session-archive' : 'sessions', query })
}

/**
 * 加载标签和当前路由对应的会话页。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function loadPage(): Promise<void> {
  // 标签仅在首次进入页面加载；本地标签 CRUD 已直接维护 tagStore，筛选/分页无需重复拉标签。
  await Promise.all([sessionStore.loadTags(), sessionStore.loadSessions(currentListQuery())])
}

/**
 * 查询当前用户个人 Skill 版本并把结果绑定到当前快速会话。
 *
 * @param targetSessionId - 需要校验的快速会话标识
 * @returns 查询完成，无论结果是否成功
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
async function refreshPersonalSkillVersion(targetSessionId = activeSessionId.value): Promise<void> {
  if (!targetSessionId || archived.value) {
    // 归档页面不参与个人 Skill 会话校验。
    return
  }
  const requestId = ++personalSkillVersionQuerySerial
  personalSkillVersionQueryState.value = { status: 'pending', error: '' }
  try {
    const user = await authStore.refreshCurrentUser()
    if (requestId !== personalSkillVersionQuerySerial || targetSessionId !== activeSessionId.value) {
      // 旧会话的查询结果不得覆盖当前路由目标。
      return
    }
    marketplaceStore.setPersonalSkillVersion(user.personalSkillVersion ?? 0)
    personalSkillVersionQueryState.value = { status: 'success', error: '' }
  } catch (error) {
    if (requestId !== personalSkillVersionQuerySerial || targetSessionId !== activeSessionId.value) {
      // 旧会话的错误也不得污染当前目标。
      return
    }
    personalSkillVersionQueryState.value = {
      status: 'error',
      error: error instanceof Error ? error.message : t('session.personalSkillVersionQueryFailed'),
    }
  }
}

async function syncActiveSessionSkills(): Promise<void> {
  if (!activeSessionId.value || archived.value || personalSkillSyncState.value.status === 'pending') return
  const synced = await sessionStore.syncPersonalSkills(activeSessionId.value)
  if (synced) {
    ElMessage.success(t('session.personalSkillSyncSuccess'))
    scheduleSkillSyncReload()
  } else {
    ElMessage.error(t('session.personalSkillSyncFailed'))
  }
}

/**
 * 选择一个会话并让聊天列跟随 URL。
 * @param id 会话标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function selectSession(id: string): void {
  mobilePane.value = 'chat'
  if (id === activeSessionId.value) sessionReloadToken.value += 1
  updateQuery({ session: id })
}

/**
 * 切换标签筛选并回到第一页。
 * @param id 标签标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function selectTag(id: string): void {
  mobilePane.value = 'list'
  updateQuery({ tag: id || undefined, page: undefined })
}

/**
 * 提交关键词筛选并回到第一页。
 * @param query 搜索关键词
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function searchSessions(query: string): void {
  mobilePane.value = 'list'
  updateQuery({ q: query || undefined, page: undefined })
}

/**
 * 清除关键字和标签筛选，回到当前会话列表第一页。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function clearFilters(): void {
  mobilePane.value = 'list'
  updateQuery({ tag: undefined, q: undefined, page: undefined })
}

/**
 * 切换会话列表分页并保留当前筛选条件。
 * @param nextPage 目标页码
 * @return 无返回值
 */
function changePage(nextPage: number): void {
  updateQuery({ page: nextPage > 1 ? String(nextPage) : undefined })
}

/**
 * 切换窄屏下当前可见的会话面板。
 * @param pane 要显示的面板
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function selectMobilePane(pane: MobilePane): void {
  mobilePane.value = pane
}

/** 打开当前快速会话的共享地址抽屉；列表请求由抽屉挂载时懒加载。 */
function openShareDrawer(): void {
  if (shareScope.value) shareDrawerOpen.value = true
}

function closeShareDrawer(): void {
  shareDrawerOpen.value = false
}

/**
 * 用 Escape 从标签或聊天面板返回会话列表。
 * @param event 键盘事件
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function handleKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape' && mobilePane.value !== 'list') mobilePane.value = 'list'
}

/**
 * 创建默认标题的新会话，并在服务端成功后立即进入聊天窗口。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function createSession(): Promise<void> {
  if (creating.value) return
  creating.value = true
  try {
    const session = await sessionStore.createSession({})
    mobilePane.value = 'chat'
    await router.push({ name: 'sessions', query: { session: session.id } })
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.createFailed'))
  } finally {
    creating.value = false
  }
}

/**
 * Fork 会话并把新副本作为当前会话打开。
 * @param id 源会话标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function forkSession(id: string): Promise<void> {
  try {
    const forked = await sessionStore.forkSession(id)
    await router.push({ name: 'sessions', query: { session: forked.id } })
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.forkFailed'))
  }
}

/**
 * 归档当前会话并在成功后关闭聊天上下文。
 * @param id 会话标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function archiveSession(id: string): Promise<void> {
  try {
    await sessionStore.archiveSession(id)
    if (activeSessionId.value === id) updateQuery({ session: undefined })
    ElMessage.success(t('session.archivedToast'))
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.archiveFailed'))
  }
}

/**
 * 恢复归档会话并回到活动会话列表。
 * @param id 会话标识
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function restoreSession(id: string): Promise<void> {
  try {
    await sessionStore.restoreSession(id)
    if (archived.value) await router.push({ name: 'sessions', query: { session: id } })
    ElMessage.success(t('session.restoredToast'))
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.restoreFailed'))
  }
}

/**
 * 永久删除归档会话并刷新当前列表。
 * @param id 会话标识
 * @return 无返回值
 */
async function deleteSession(id: string): Promise<void> {
  try {
    await sessionStore.deleteSession(id)
    if (activeSessionId.value === id) updateQuery({ session: undefined })
    ElMessage.success(t('session.deletedToast'))
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.deleteFailed'))
  }
}

/**
 * 批量归档选中的活动会话，单个失败不阻塞其余归档。
 *
 * @param ids 会话标识集合
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
async function archiveSessions(ids: string[]): Promise<void> {
  try {
    const result = await sessionStore.batchArchiveSessions(ids)
    handleBatchResult(result, 'archive')
    if (activeSessionId.value && result.successIds.includes(activeSessionId.value)) updateQuery({ session: undefined })
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.archiveFailed'))
  }
}

/**
 * 批量永久删除选中的归档会话，单个失败不阻塞其余删除。
 * @param ids 会话标识集合
 * @return 无返回值
 */
async function deleteSessions(ids: string[]): Promise<void> {
  try {
    const result = await sessionStore.batchDeleteSessions(ids)
    handleBatchResult(result, 'delete')
    if (activeSessionId.value && result.successIds.includes(activeSessionId.value)) updateQuery({ session: undefined })
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.deleteFailed'))
  }
}

/**
 * 显示批量动作的成功和部分失败反馈。
 *
 * @param result 批量动作结果
 * @param action 批量动作类型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
function handleBatchResult(result: BatchSessionActionResult, action: 'archive' | 'delete'): void {
  const success = result.successIds.length
  const failed = result.failed.length
  if (success) {
    ElMessage.success(t(action === 'archive' ? 'session.batchArchivedToast' : 'session.batchDeletedToast', { count: success }))
  }
  if (failed) {
    notifyError(t(action === 'archive' ? 'session.batchArchiveFailedToast' : 'session.batchDeleteFailedToast', { count: failed }))
  }
}

/**
 * 手动重命名会话。
 * @param id 会话标识
 * @param title 新标题
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function renameSession(id: string, title: string): Promise<void> {
  try {
    await sessionStore.renameSession(id, title)
    ElMessage.success(t('session.renamedToast'))
  } catch (error) {
    notifyError(error instanceof Error ? error.message : t('session.renameFailed'))
  }
}

// 多源数组写法按元素浅比较：仅切 session 参数时不重拉列表，筛选/分页/归档切换才重拉会话列表。
watch([() => route.name, () => route.query.tag, () => route.query.q, () => route.query.page], () => {
  void sessionStore.loadSessions(currentListQuery())
})
watch(() => route.query.session, (sessionId) => {
  if (sessionId) mobilePane.value = 'chat'
  shareDrawerOpen.value = false
})
// 个人 Skill 版本检查统一由当前会话 ID 驱动，initial 与切换各触发一次，避免与 loadPage 重复请求 /auth/me。
watch(activeSessionId, (sessionId, previousId) => {
  if (sessionId && sessionId !== previousId && !archived.value) {
    void refreshPersonalSkillVersion(sessionId)
  } else if (!sessionId) {
    personalSkillVersionQueryState.value = { status: 'idle', error: '' }
  }
}, { immediate: true })
watch([activeSessionId, archived], () => cancelSkillSyncReload())
onMounted(() => {
  if (route.query.session) mobilePane.value = 'chat'
  window.addEventListener('keydown', handleKeydown)
  void loadPage()
})
onBeforeUnmount(() => {
  personalSkillVersionQuerySerial += 1
  window.removeEventListener('keydown', handleKeydown)
})
</script>

<template>
  <main class="session-mode-page" data-testid="session-mode-page">
    <nav class="session-mobile-nav" :aria-label="t('session.mobileNavAria')">
      <button data-testid="mobile-pane-tags" :class="{ 'is-active': mobilePane === 'tags' }" type="button" @click="selectMobilePane('tags')">{{ t('session.mobilePaneTags') }}</button>
      <button data-testid="mobile-pane-list" :class="{ 'is-active': mobilePane === 'list' }" type="button" @click="selectMobilePane('list')">{{ t('session.mobilePaneList') }}</button>
      <button data-testid="mobile-pane-chat" :class="{ 'is-active': mobilePane === 'chat' }" type="button" @click="selectMobilePane('chat')">{{ t('session.mobilePaneChat') }}</button>
    </nav>

    <div class="session-mode-page__columns">
      <SessionTagRail :class="{ 'is-mobile-visible': mobilePane === 'tags' }" :selected-tag-id="selectedTagId" @select="selectTag" />
      <SessionListPane
        :class="{ 'is-mobile-visible': mobilePane === 'list' }"
        :active-session-id="activeSessionId"
        :archived="archived"
        :search-query="searchQuery"
        :has-filters="hasFilters"
        :create-pending="creating"
        :selected-tag-id="selectedTagId"
        @create="createSession"
        @select="selectSession"
        @search="searchSessions"
        @clear-filters="clearFilters"
        @clear-tag="selectTag('')"
        @page-change="changePage"
        @archive="archiveSession"
        @batch-archive="archiveSessions"
        @restore="restoreSession"
        @delete="deleteSession"
        @batch-delete="deleteSessions"
        @fork="forkSession"
        @rename="renameSession"
      />
      <div class="session-chat-column" :class="{ 'is-mobile-visible': mobilePane === 'chat' }">
        <SessionChatPane :session-id="activeSessionId" :read-only="archived" :reload-token="sessionReloadToken">
          <template #actions>
            <button
              type="button"
              class="session-mode-page__share"
              data-testid="session-share-entry"
              :disabled="!shareScope"
              @click="openShareDrawer"
            >↗ {{ t('share.title') }}</button>
          </template>
          <template #notice>
            <section v-if="showPersonalSkillSync" class="session-skill-sync" :class="{ 'session-skill-sync--error': isPersonalSkillSyncError, 'session-skill-sync--success': personalSkillSyncState.status === 'success' }" data-testid="session-skill-sync" role="status" aria-live="polite" :aria-busy="personalSkillSyncState.status === 'pending'">
              <span class="session-skill-sync__icon" aria-hidden="true">✦</span>
              <div class="session-skill-sync__content">
                <strong v-if="personalSkillVersionQueryState.status === 'error'">{{ t('session.personalSkillVersionQueryFailed') }}</strong>
                <strong v-else-if="personalSkillSyncState.status === 'pending'">{{ t('session.personalSkillSyncing') }}</strong>
                <strong v-else-if="personalSkillSyncState.status === 'error'">{{ t('session.personalSkillSyncFailed') }}</strong>
                <strong v-else-if="personalSkillSyncState.status === 'success'">{{ t('session.personalSkillSyncSuccess') }}</strong>
                <strong v-else>{{ t('session.personalSkillVersionChanged') }}</strong>
                <p v-if="personalSkillVersionQueryState.status === 'error'">{{ personalSkillVersionQueryState.error }}</p>
                <p v-else-if="personalSkillSyncState.status === 'pending'">{{ t('session.personalSkillSyncHint') }}</p>
                <p v-else-if="personalSkillSyncState.status === 'error'">{{ personalSkillSyncState.error }}</p>
                <p v-else-if="personalSkillSyncState.status === 'success'">{{ t('session.personalSkillRefreshHint') }}</p>
                <p v-else>{{ t('session.personalSkillVersionChangedHint') }}</p>
              </div>
              <button v-if="personalSkillVersionQueryState.status === 'error'" type="button" @click="refreshPersonalSkillVersion()">{{ t('session.personalSkillVersionQueryRetry') }}</button>
              <button v-else-if="personalSkillSyncState.status === 'success'" type="button" data-testid="session-skill-refresh" @click="reloadCurrentPage">↻ {{ t('session.personalSkillRefreshPage') }}</button>
              <button v-else type="button" :disabled="personalSkillSyncState.status === 'pending'" @click="syncActiveSessionSkills">{{ personalSkillSyncState.status === 'pending' ? t('session.personalSkillSyncing') : personalSkillSyncState.status === 'error' ? t('session.personalSkillSyncRetry') : t('session.personalSkillSyncNow') }}</button>
            </section>
          </template>
        </SessionChatPane>
      </div>
    </div>
    <SessionShareLinksDrawer v-if="shareDrawerOpen && shareScope" :key="`${shareScope.type}:${shareScope.id}`" :scope="shareScope" @close="closeShareDrawer" />
  </main>
</template>

<style lang="scss" scoped>
.session-mode-page {
  display: flex;
  height: calc(100vh - 5.65rem);
  height: calc(100dvh - 5.65rem);
  min-height: 32rem;
  flex-direction: column;
  gap: 0.65rem;
}

.session-mode-page__share {
  min-height: 2rem;
  padding: 0 0.7rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-accent);
  cursor: pointer;
  font: inherit;
  font-size: 0.7rem;
  font-weight: 800;
  white-space: nowrap;
}
.session-mode-page__share:hover:not(:disabled) { background: var(--color-accent-soft); }
.session-mode-page__share:disabled { cursor: default; opacity: 0.45; }

.session-mode-page__columns {
  display: grid;
  min-height: 0;
  flex: 1;
  grid-template-columns: 4.75rem 16.5rem minmax(0, 1fr);
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-xl);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel);
}

.session-mode-page__columns > * { min-height: 0; }
.session-chat-column { display: flex; min-width: 0; min-height: 0; flex-direction: column; }
.session-chat-column > :deep(.session-chat-pane) { min-height: 0; flex: 1; }

.session-mobile-nav { display: none; }

.session-skill-sync {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 0.65rem;
  margin: 0.7rem 0.85rem 0;
  padding: 0.5rem 0.7rem;
  border: 1px solid rgba(196, 125, 14, 0.3);
  border-radius: var(--radius-md);
  background: var(--color-warning-soft);
  color: var(--color-text-secondary);
}
.session-skill-sync__icon { display: grid; width: 1.7rem; height: 1.7rem; flex: 0 0 auto; place-items: center; border-radius: var(--radius-sm); background: var(--color-surface); color: var(--color-warning); font-size: 0.82rem; }
.session-skill-sync__content { min-width: 0; flex: 1; }
.session-skill-sync strong { display: block; color: var(--color-text-primary); font-size: 0.74rem; line-height: 1.35; }
.session-skill-sync p { margin: 0.1rem 0 0; color: var(--color-text-muted); font-size: 0.68rem; line-height: 1.4; overflow-wrap: anywhere; }
.session-skill-sync button {
  min-height: 2rem;
  flex: 0 0 auto;
  margin-left: auto;
  padding: 0 0.75rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-accent-strong);
  cursor: pointer;
  font: inherit;
  font-size: 0.7rem;
  font-weight: 700;
  white-space: nowrap;
}
.session-skill-sync button:hover:not(:disabled) { border-color: var(--color-accent); background: var(--color-accent-soft); }
.session-skill-sync button:disabled { cursor: wait; opacity: 0.65; }
.session-skill-sync--error { border-color: var(--color-danger-line); background: var(--color-danger-soft); }
.session-skill-sync--error .session-skill-sync__icon { color: var(--color-danger); }
.session-skill-sync--success { border-color: var(--color-accent-line); background: var(--color-accent-soft); }
.session-skill-sync--success .session-skill-sync__icon { color: var(--color-accent); }

@media (max-width: 72rem) {
  .session-mode-page__columns { grid-template-columns: 4.5rem 14.5rem minmax(0, 1fr); }
}

@media (max-width: 40rem) {
  .session-mode-page { height: calc(100vh - 5.75rem); height: calc(100dvh - 5.75rem); min-height: 28rem; }
  .session-mobile-nav { display: grid; grid-template-columns: repeat(3, 1fr); gap: 0.3rem; padding: 0.25rem; border: 1px solid var(--color-border); border-radius: var(--radius-md); background: var(--color-surface); }
  .session-mobile-nav button { padding: 0.6rem 0.4rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font: inherit; font-size: 0.75rem; font-weight: 750; }
  .session-mobile-nav button.is-active { background: var(--color-accent-soft); color: var(--color-accent); }
  .session-mode-page__columns { display: flex; flex-direction: column; overflow: hidden; }
  .session-mode-page__columns > * { display: none; min-height: 0; flex: 1; }
  .session-mode-page__columns > *.is-mobile-visible { display: flex; }
  .session-chat-column > :deep(.session-chat-pane) { min-height: 0; flex: 1; }
  .session-skill-sync { margin: 0.5rem 0.55rem 0; }
}
</style>

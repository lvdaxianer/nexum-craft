<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { useI18n } from '@/i18n'
import { useSessionCachePreference } from '../cache-preference'
import { setMonitorRecentKeysProvider, useSessionMonitorStore } from '../monitor.store'
import { useRecentOpenedTracker } from '../recent-opened'
import { createPermissionNotificationController, type PermissionNotificationController } from '../permission-notification-controller'
import { getSessionProgressHub, resetSessionProgressHub } from '../progress-hub-runtime'
import { monitorStatusLabel, monitorStatusTone } from '../labels'
import { FOCUS_QUERY_PARAM, MONITOR_RECENT_QUERY_LIMIT, TARGET_ID_PATTERN } from '../constants'
import { formatFocusTarget, parseFocusTarget, targetFromMonitorItem, type MonitorTarget, type SessionMonitorItem } from '../types'
import SessionFocusChatHost from './SessionFocusChatHost.vue'
import SessionFocusDrawer from './SessionFocusDrawer.vue'
import SessionFocusMiniCard from './SessionFocusMiniCard.vue'

const props = withDefaults(defineProps<{ enableMonitor?: boolean }>(), { enableMonitor: true })

const FOCUS_NARROW_BREAKPOINT_PX = 1040

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const store = useSessionMonitorStore()
useSessionCachePreference()
const authStore = useAuthStore()
const recentOpened = useRecentOpenedTracker(() => authStore.currentUser?.id)
setMonitorRecentKeysProvider(() => recentOpened.topKeys(MONITOR_RECENT_QUERY_LIMIT))

const isNarrow = shallowRef(window.innerWidth < FOCUS_NARROW_BREAKPOINT_PX)
const resolvedTitle = shallowRef('')
const lastSelectedKey = shallowRef('')
let permissionController: PermissionNotificationController | null = null

const activeKey = computed(() => store.cacheState.activeTargetKey)
const activeItem = computed(() => (activeKey.value ? store.findMonitorItem(activeKey.value) : undefined))
const recentKeysSignature = computed(() => recentOpened.topKeys(MONITOR_RECENT_QUERY_LIMIT).join(','))
const activeTarget = computed(() => (activeKey.value ? parseFocusTarget(activeKey.value) : undefined))
const forceCardCollapsed = computed(() => isNarrow.value && store.cacheState.drawerOpen)
const drawerTitle = computed(() => resolvedTitle.value || activeItem.value?.title || t('sessionFocus.defaultTitle'))
const drawerStatusLabel = computed(() => (activeItem.value ? monitorStatusLabel(activeItem.value.status) : ''))
const drawerStatusTone = computed(() => (activeItem.value ? monitorStatusTone(activeItem.value.status) : 'idle'))
const isActiveHot = computed(() => Boolean(activeKey.value && store.cacheState.hotTargetKeys.includes(activeKey.value)))
const workbenchPath = computed(() => {
  const target = activeTarget.value
  return target?.kind === 'WORKSPACE' ? `/workspaces/${target.workspaceId}/session` : ''
})

watch(activeKey, () => { resolvedTitle.value = '' })
watch(
  [() => store.items, () => store.cacheState.hotTargetKeys],
  () => { syncHubStreams() },
  { deep: true },
)
watch(() => route.query[FOCUS_QUERY_PARAM], (raw) => { handleFocusRouteQuery(raw) }, { immediate: true })
watch(() => [route.path, route.query.session], () => recordFullPageOpen(), { immediate: true })
watch(recentKeysSignature, (next, previous) => {
  // 最近打开键顺序变化且已登录监控开启时立即刷新以拉取最新 recentItems
  if (props.enableMonitor && authStore.isAuthenticated && next !== previous) void store.refreshNow()
})
watch(() => authStore.isAuthenticated, (authenticated) => {
  if (authenticated && props.enableMonitor) {
    store.start()
    startPermissionNotifications()
  }
  if (!authenticated) {
    stopPermissionNotifications()
    store.reset()
    resetSessionProgressHub()
  }
})

onMounted(() => {
  if (props.enableMonitor && authStore.isAuthenticated) {
    store.start()
    startPermissionNotifications()
  }
  window.addEventListener('keydown', onWindowKeydown)
  window.addEventListener('resize', onWindowResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onWindowKeydown)
  window.removeEventListener('resize', onWindowResize)
  stopPermissionNotifications()
  store.stop()
  resetSessionProgressHub()
})

/**
 * 点击小卡片某行：若完整页已展示同一会话则聚焦原聊天，否则打开抽屉并 push URL 参数。
 *
 * @param itemKey 监控项稳定键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleSelectRow(itemKey: string): void {
  const item = store.findMonitorItem(itemKey)
  const target = item ? targetFromMonitorItem(item) : undefined
  if (!item || !target) return
  recentOpened.recordOpen(formatFocusTarget(target))
  lastSelectedKey.value = itemKey
  if (isTargetDisplayedInFullPage(target)) {
    void focusExistingPageChat()
    return
  }
  const focusValue = formatFocusTarget(target)
  store.openCacheTarget(item.key)
  if (route.query[FOCUS_QUERY_PARAM] !== focusValue) {
    void router.push({ query: { ...route.query, [FOCUS_QUERY_PARAM]: focusValue } })
  }
}

/**
 * 路由 focusSession 参数变化同步抽屉开关；支持前进/后退与刷新恢复。
 *
 * @param raw 当前 query 中的原始参数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleFocusRouteQuery(raw: unknown): void {
  const rawString = typeof raw === 'string' ? raw : null
  const target = parseFocusTarget(rawString)
  if (!target || !rawString) {
    store.closeCacheDrawer()
    return
  }
  if (isTargetDisplayedInFullPage(target)) {
    store.closeCacheDrawer()
    return
  }
  const targetKey = formatFocusTarget(target)
  recentOpened.recordOpen(targetKey)
  if (activeKey.value !== targetKey || !store.cacheState.drawerOpen) store.openCacheTarget(targetKey)
}

/**
 * 记录完整会话页当前正在展示的会话目标（工作区会话页与快速会话页），用于「最近打开」分组。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function recordFullPageOpen(): void {
  const workspaceMatch = route.path.match(/\/workspaces\/([^/]+)\/session$/)
  // 项目内工作区完整会话页（含 projects/:id/workspaces/:id/session 别名路径）
  if (workspaceMatch?.[1] && TARGET_ID_PATTERN.test(workspaceMatch[1])) {
    recentOpened.recordOpen(formatFocusTarget({ kind: 'WORKSPACE', workspaceId: workspaceMatch[1] }))
    return
  }
  const quickId = route.name === 'sessions' && typeof route.query.session === 'string' ? route.query.session : ''
  // 独立快速会话页显式选中会话
  if (quickId && TARGET_ID_PATTERN.test(quickId)) {
    recentOpened.recordOpen(formatFocusTarget({ kind: 'QUICK', conversationSessionId: quickId }))
  }
}

/**
 * 关闭抽屉并移除地址栏 focusSession 参数（抽屉 DOM 与热槽均保留挂载）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
/**
 * 合并主监控列表与最近目标列表并按稳定键去重，作为授权补偿候选池。
 *
 * @returns 去重后的监控项列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function listAllMonitorItems(): SessionMonitorItem[] {
  const seen = new Set<string>()
  const result: SessionMonitorItem[] = []
  for (const row of [...store.items, ...store.recentItems]) {
    // 按稳定键去重合并主列表与最近目标列表
    if (seen.has(row.key)) continue
    seen.add(row.key)
    result.push(row)
  }
  return result
}

/**
 * 点击授权通知后的目标打开逻辑：复用现有 focusSession 抽屉或聚焦原完整页聊天。
 *
 * @param targetKey 会话目标稳定键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function openPermissionTarget(targetKey: string): void {
  const target = parseFocusTarget(targetKey)
  if (!target) return
  // 若当前完整页已展示该会话则聚焦原聊天，不额外挂载抽屉实例
  if (isTargetDisplayedInFullPage(target)) {
    void focusExistingPageChat()
    return
  }
  // URL 参数未变化时 watch 不触发，需显式打开缓存抽屉
  if (route.query[FOCUS_QUERY_PARAM] === targetKey) store.openCacheTarget(targetKey)
  else void router.push({ query: { ...route.query, [FOCUS_QUERY_PARAM]: targetKey } })
}

/**
 * 启动授权确认通知控制器（幂等，未登录或未开启监控时跳过）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function startPermissionNotifications(): void {
  if (permissionController || !props.enableMonitor || !authStore.isAuthenticated) return
  permissionController = createPermissionNotificationController({
    resolveCandidates: listAllMonitorItems,
    openTarget: openPermissionTarget,
  })
  permissionController.start()
}

/**
 * 停止并释放授权确认通知控制器（登出或布局卸载时调用）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function stopPermissionNotifications(): void {
  permissionController?.stop()
  permissionController = null
}

function closeDrawerWithNavigation(): void {
  store.closeCacheDrawer()
  if (route.query[FOCUS_QUERY_PARAM] === undefined) return
  const nextQuery = { ...route.query }
  delete nextQuery[FOCUS_QUERY_PARAM]
  void router.replace({ query: nextQuery }).then(() => restoreTriggerFocus())
}

/**
 * 判断目标是否正是当前完整页面正在展示的会话，避免同时挂载两份交互式聊天。
 *
 * @param target 会话目标
 * @returns 是否已在原页面展示
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isTargetDisplayedInFullPage(target: MonitorTarget): boolean {
  if (target.kind === 'WORKSPACE') {
    return route.path.endsWith(`/workspaces/${target.workspaceId}/session`)
  }
  return (route.path === '/sessions' || route.name === 'sessions')
    && String(route.query.session ?? '') === target.conversationSessionId
}

/**
 * 当前页已有同一会话聊天时关闭抽屉、滚动并聚焦原聊天区域。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function focusExistingPageChat(): Promise<void> {
  store.closeCacheDrawer()
  if (route.query[FOCUS_QUERY_PARAM] !== undefined) {
    const nextQuery = { ...route.query }
    delete nextQuery[FOCUS_QUERY_PARAM]
    await router.replace({ query: nextQuery })
  }
  await nextTick()
  const chatElement = document.querySelector('.agent-chat-surface, .session-chat-pane, .chat-column')
  if (chatElement instanceof HTMLElement) {
    if (typeof chatElement.scrollIntoView === 'function') chatElement.scrollIntoView({ block: 'nearest' })
    chatElement.focus?.()
  }
  ElMessage.info(t('sessionFocus.alreadyOnPage'))
}

/**
 * 抽屉「工作台」按钮跳转到完整工作区会话页（导航后原 query 被替换、抽屉自动关闭）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleOpenWorkbench(): void {
  const path = workbenchPath.value
  if (!path) return
  store.closeCacheDrawer()
  void router.push(path)
}

/**
 * 抽屉顶栏星标切换当前目标是否固定到热缓存。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleToggleHot(): void {
  const key = activeKey.value
  if (!key) return
  if (isActiveHot.value) store.unpinCacheTarget(key)
  else store.pinCacheTarget(key)
}

/**
 * 子聊天视图加载完成回调：只接收当前活动目标的标题更新头部。
 *
 * @param targetKey 子视图目标键
 * @param title 会话标题
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleViewLoaded(targetKey: string, title: string): void {
  if (targetKey === activeKey.value) resolvedTitle.value = title
}

/**
 * 将监控列表与热槽数量同步给全局进度 Hub，保证后台流不重复且总 SSE 不超预算。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function syncHubStreams(): void {
  const hub = getSessionProgressHub()
  const hotSet = new Set(store.cacheState.hotTargetKeys)
  hub.syncSubscriptions(store.items, hotSet.size, hotSet)
}

/**
 * ESC 关闭抽屉（内层组件若已 preventDefault 则尊重内层弹层）。
 *
 * @param event 键盘事件
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function onWindowKeydown(event: KeyboardEvent): void {
  if (event.key !== 'Escape' || event.defaultPrevented || !store.cacheState.drawerOpen) return
  closeDrawerWithNavigation()
}

/**
 * 视口宽度变化更新窄屏标记。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function onWindowResize(): void {
  isNarrow.value = window.innerWidth < FOCUS_NARROW_BREAKPOINT_PX
}

/**
 * 抽屉关闭后把焦点还给触发的小卡片行按钮。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function restoreTriggerFocus(): void {
  void nextTick(() => {
    if (!lastSelectedKey.value) return
    const escapedKey = typeof CSS !== 'undefined' && CSS.escape ? CSS.escape(lastSelectedKey.value) : lastSelectedKey.value.replace(/"/g, '')
    const selector = `[data-session-key="${escapedKey}"]`
    document.querySelector<HTMLButtonElement>(selector)?.focus()
  })
}
</script>

<template>
  <div class="focus-dock" :class="{ 'is-drawer-open': store.cacheState.drawerOpen }">
    <SessionFocusMiniCard :force-collapsed="forceCardCollapsed" @select="handleSelectRow" />
    <SessionFocusDrawer
      :open="store.cacheState.drawerOpen"
      :title="drawerTitle"
      :status-label="drawerStatusLabel"
      :status-tone="drawerStatusTone"
      :is-hot="isActiveHot"
      :workbench-path="workbenchPath"
      @close="closeDrawerWithNavigation"
      @toggle-hot="handleToggleHot"
      @open-workbench="handleOpenWorkbench"
    >
      <SessionFocusChatHost @loaded="handleViewLoaded" />
    </SessionFocusDrawer>
  </div>
</template>

<style lang="scss" scoped>
.focus-dock {
  position: fixed;
  top: 16px;
  right: 16px;
  bottom: 16px;
  z-index: 1900;
  display: flex;
  align-items: stretch;
  justify-content: flex-end;
  pointer-events: none;
  --drawer-w: min(640px, 90vw);
}
.focus-dock > * { pointer-events: auto; }
</style>

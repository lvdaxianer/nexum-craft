<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import { setMonitorRecentKeysProvider, useSessionMonitorStore } from '../monitor.store'
import { useRecentOpenedTracker } from '../recent-opened'
import { createPermissionNotificationController, type PermissionNotificationController } from '../permission-notification-controller'
import { getSessionProgressHub, resetSessionProgressHub } from '../progress-hub-runtime'
import { LEGACY_FOCUS_QUERY_KEY, MONITOR_RECENT_QUERY_LIMIT } from '../constants'
import {
  formatFocusTarget,
  parseFocusTarget,
  resolveRouteSessionTarget,
  sessionRouteLocation,
  targetFromMonitorItem,
  type MonitorTarget,
  type SessionMonitorItem,
} from '../types'
import SessionFocusMiniCard from './SessionFocusMiniCard.vue'
import { useDockDrag } from '../use-dock-drag'

const props = withDefaults(defineProps<{ enableMonitor?: boolean }>(), { enableMonitor: true })

const route = useRoute()
const router = useRouter()
const store = useSessionMonitorStore()
const dockRef = shallowRef<HTMLElement | null>(null)
const { isDragging, dockStyle, handleDockPointerDown, resetDockPosition } = useDockDrag(dockRef)
const authStore = useAuthStore()
const recentOpened = useRecentOpenedTracker(() => authStore.currentUser?.id)
setMonitorRecentKeysProvider(() => recentOpened.topKeys(MONITOR_RECENT_QUERY_LIMIT))

let permissionController: PermissionNotificationController | null = null
let monitorStarted = false

const routeTarget = computed(() => resolveRouteSessionTarget(route.path, route.name, route.query.session))
const currentTargetKey = computed(() => (routeTarget.value ? formatFocusTarget(routeTarget.value) : ''))
const recentKeysSignature = computed(() => recentOpened.topKeys(MONITOR_RECENT_QUERY_LIMIT).join(','))

const runningKeysSignature = computed(() => store.items
  .filter((item) => item.status === 'RUNNING')
  .map((item) => item.key)
  .join('|'))

// 进度 Hub 只订阅 RUNNING 项：仅当运行中 key 集合或顺序变化时重同步，避免每次进展文本更新触发流重扫。
watch(runningKeysSignature, () => { getSessionProgressHub().syncSubscriptions(store.items) }, { immediate: true })
watch(() => route.query[LEGACY_FOCUS_QUERY_KEY], (raw) => handleLegacyFocusQuery(raw), { immediate: true })
watch(() => [route.path, route.query.session], () => recordFullPageOpen(), { immediate: true })
watch(recentKeysSignature, (next, previous) => {
  // 最近打开键顺序变化且已登录监控开启时立即刷新以拉取最新 recentItems
  if (props.enableMonitor && authStore.isAuthenticated && next !== previous) void store.refreshCoalesced()
})
watch(() => authStore.isAuthenticated, (authenticated) => {
  if (authenticated) {
    startMonitor()
  } else {
    monitorStarted = false
    stopPermissionNotifications()
    store.reset()
    resetSessionProgressHub()
  }
})

onMounted(() => {
  startMonitor()
})

onBeforeUnmount(() => {
  monitorStarted = false
  stopPermissionNotifications()
  store.stop()
  resetSessionProgressHub()
})

/**
 * 启动常驻会话监控，合并认证监听与挂载时机，避免重复启动。
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function startMonitor(): void {
  if (monitorStarted || !props.enableMonitor || !authStore.isAuthenticated) return
  monitorStarted = true
  store.start()
  startPermissionNotifications()
}

/**
 * 点击小卡片某行：直接跳转主页面到对应完整会话页；已在该页则仅聚焦现有聊天区域。
 *
 * @param itemKey 监控项稳定键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function handleSelectRow(itemKey: string): void {
  const item = store.findMonitorItem(itemKey)
  const target = item ? targetFromMonitorItem(item) : undefined
  if (!item || !target) return
  recentOpened.recordOpen(formatFocusTarget(target))
  navigateToTarget(target)
}

/**
 * 统一目标导航：已在目标完整会话页时只聚焦原聊天，否则 push 干净会话路由。
 *
 * @param target 会话目标
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function navigateToTarget(target: MonitorTarget): void {
  // 当前完整页已是该会话时不重复 push 路由，仅滚动并聚焦页面中的聊天组件
  if (routeTarget.value && formatFocusTarget(routeTarget.value) === formatFocusTarget(target)) {
    void focusExistingPageChat()
    return
  }
  void router.push(sessionRouteLocation(target))
}

/**
 * 处理历史遗留 URL 中的 focusSession 查询参数：有效目标重定向到完整会话页，非法值剔除参数。
 * 应用内不再生成 focusSession，此处理只为兼容用户浏览器历史与旧书签。
 *
 * @param raw 当前 query 中的 focusSession 原始值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function handleLegacyFocusQuery(raw: unknown): void {
  if (raw === undefined) return
  const target = typeof raw === 'string' ? parseFocusTarget(raw) : undefined
  // 合法旧目标重定向到真实会话页路由（replace 避免浏览器后退又回到旧参数）
  if (target) {
    recentOpened.recordOpen(formatFocusTarget(target))
    void router.replace(sessionRouteLocation(target))
    return
  }
  // 非法旧参数仅剔除该键并保留其余查询参数
  const nextQuery = { ...route.query }
  delete nextQuery[LEGACY_FOCUS_QUERY_KEY]
  void router.replace({ query: nextQuery })
}

/**
 * 记录完整会话页当前正在展示的会话目标（工作区会话页与快速会话页），用于「最近打开」分组。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function recordFullPageOpen(): void {
  if (routeTarget.value) recentOpened.recordOpen(formatFocusTarget(routeTarget.value))
}

/**
 * 滚动并聚焦当前完整页已有的聊天区域，不创建第二份聊天实例。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
async function focusExistingPageChat(): Promise<void> {
  await nextTick()
  const chatElement = document.querySelector<HTMLElement>(
    '.agent-chat-surface textarea, .agent-chat-surface, .session-chat-pane, .chat-column',
  )
  if (!chatElement) return
  chatElement.scrollIntoView?.({ block: 'nearest' })
  chatElement.focus?.()
}

/**
 * 合并主监控列表与最近目标列表并按稳定键去重，作为授权补偿候选池。
 *
 * @returns 去重后的监控项列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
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
 * 点击授权通知后跳转到对应完整会话页（若已在该页则聚焦聊天），不再打开抽屉。
 *
 * @param targetKey 会话目标稳定键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function openPermissionTarget(targetKey: string): void {
  const target = parseFocusTarget(targetKey)
  if (target) navigateToTarget(target)
}

/**
 * 启动授权确认通知控制器（幂等，未登录或未开启监控时跳过）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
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
 * @date 2026-12-27
 */
function stopPermissionNotifications(): void {
  permissionController?.stop()
  permissionController = null
}
</script>

<template>
  <div
    ref="dockRef"
    class="focus-dock"
    :class="{ 'is-dragging': isDragging }"
    :style="dockStyle"
    data-testid="focus-dock"
    @pointerdown="handleDockPointerDown"
  >
    <SessionFocusMiniCard
      :current-target-key="currentTargetKey"
      @select="handleSelectRow"
      @reset-position="resetDockPosition"
    />
  </div>
</template>

<style lang="scss" scoped>
.focus-dock {
  position: fixed;
  right: 16px;
  bottom: 16px;
  width: max-content;
  z-index: 1900;
  pointer-events: none;
}
.focus-dock > * { pointer-events: auto; }
.focus-dock.is-dragging :deep(.session-mini-card) {
  box-shadow: 0 1.2rem 2.8rem rgba(20, 32, 24, 0.22);
}
.focus-dock.is-dragging :deep(.session-mini-card__head) { cursor: grabbing; }
</style>

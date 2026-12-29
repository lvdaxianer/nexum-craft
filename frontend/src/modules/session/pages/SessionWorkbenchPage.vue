<script setup lang="ts">
import { computed, defineAsyncComponent, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import { useMarketplaceStore } from '@/modules/marketplace/stores/marketplace.store'
import { useAuthStore } from '@/modules/auth/stores/auth.store'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { isHttpApiMode } from '@/api'
import AgentPanel from '@/modules/coding/components/AgentPanel.vue'
import WorkspaceTerminal from '../components/WorkspaceTerminal.vue'
import WorkspaceDrawer from '@/modules/workspace/components/WorkspaceDrawer.vue'
import WorkspaceTabStrip from '@/modules/workspace/components/WorkspaceTabStrip.vue'
import WorkspaceContextMenu from '@/modules/workspace/components/WorkspaceContextMenu.vue'
import WorkspaceRenameDialog from '@/modules/workspace/components/WorkspaceRenameDialog.vue'
import WorkspaceVersionDrawer from '@/modules/workspace/components/WorkspaceVersionDrawer.vue'
import SessionShareLinksDrawer from '../components/SessionShareLinksDrawer.vue'
import type { ArticleShareScope } from '../article-share-api'
import { ElButton, ElIcon, ElMessageBox } from 'element-plus'
import { FolderOpened } from '@element-plus/icons-vue'
import { getCodingWorkspace } from '@/modules/coding/api'
import { archiveSessionRequest, createSessionNexumAdapter, getSessionBindingRequest, restoreSessionRequest, syncWorkspacePersonalSkillsRequest, type SessionBindingRecord } from '../api'
import {
  ensureSourcePreparation,
  hasIncompleteSourcePreparation,
  markSourcePreparationSendFailure,
  readSourcePreparation,
  reconcileSourcePreparationFromFiles,
  retryFailedSourcePreparation,
  sendStoredSourcePreparation,
  withSourcePreparationEvents,
  type SourcePreparationInput,
  type SourcePreparationRepository,
} from '../source-preparation'
import { useI18n } from '@/i18n'
import { withChatCompletionNotification } from '@/utils/chat-completion-notify'
import { reloadCurrentPage } from '@/utils/browser'
import { usePageReloadScheduler } from '../use-page-reload'
import { sessionRuntime } from '../session-runtime/session-runtime'

const { t } = useI18n()

const route = useRoute()
const workspaceStore = useWorkspaceStore()
const marketplaceStore = useMarketplaceStore()
const authStore = useAuthStore()
// 编辑器抽屉异步加载： Monaco 本体本就走动态 import，抽屉壳也不阻塞会话页首屏
const WorkspaceEditorDrawer = defineAsyncComponent(() => import('@/modules/coding/components/WorkspaceEditorDrawer.vue'))
const workspaceId = computed(() => String(route.params.id ?? ''))
const sessionBinding = shallowRef<SessionBindingRecord | null>(null)
const sessionLoading = shallowRef(false)
const sessionError = shallowRef('')
const personalSkillSyncState = shallowRef<{ status: 'idle' | 'pending' | 'success' | 'error'; error: string }>({ status: 'idle', error: '' })
const personalSkillVersionQueryState = shallowRef<{ status: 'idle' | 'pending' | 'success' | 'error'; error: string }>({ status: 'idle', error: '' })
const { scheduleReload: scheduleSkillSyncReload, cancelScheduledReload: cancelSkillSyncReload } = usePageReloadScheduler()
const archiveLoading = shallowRef(false)
const restoreLoading = shallowRef(false)
const sessionAdapter = shallowRef<ChatProtocolAdapter | null>(null)
const sourcePreparationSending = shallowRef<string | null>(null)
const sourcePreparationRetrying = shallowRef<string | 'batch' | null>(null)
const sourcePreparationError = shallowRef('')
const sourcePreparation = shallowRef<SourcePreparationInput | null>(null)
const hasRuntimeMask = computed(() => sessionLoading.value || Boolean(sessionError.value))
const isRuntimeBlocked = computed(() => hasRuntimeMask.value || sessionBinding.value?.status === 'ARCHIVED')
let sessionRequestSerial = 0
let personalSkillVersionQuerySerial = 0
let runtimeKey = ''
const useApiSession = isHttpApiMode
const sourcePreparationRepositories = computed(() => sourcePreparation.value?.repositories ?? [])
const sourcePreparationReadyCount = computed(() => sourcePreparationRepositories.value.filter((item) => item.status === 'READY').length)
const sourcePreparationHasPending = computed(() => hasIncompleteSourcePreparation(sourcePreparation.value))
const sourcePreparationRetryableCount = computed(() => sourcePreparationRepositories.value.filter(canRetrySourceRepository).length)
const sourcePreparationCanRetry = computed(() => sourcePreparationRetryableCount.value > 0 && Boolean(sessionAdapter.value && sessionBinding.value?.status !== 'ARCHIVED'))
const sourcePreparationSessionActive = computed(() => sessionBinding.value?.status !== 'ARCHIVED')
const currentPersonalSkillVersion = computed(() => authStore.currentUser?.personalSkillVersion
  ?? marketplaceStore.personalSkillVersion
  ?? 0)
const personalSkillVersionMismatch = computed(() => Boolean(
  sessionBinding.value
  && personalSkillVersionQueryState.value.status === 'success'
  && currentPersonalSkillVersion.value > 0
  && (sessionBinding.value.personalSkillVersion == null
    || sessionBinding.value.personalSkillVersion !== currentPersonalSkillVersion.value)
  && personalSkillSyncState.value.status !== 'success',
))
const shouldShowPersonalSkillSync = computed(() => Boolean(
  sessionBinding.value
  && sessionBinding.value.status !== 'ARCHIVED'
  && (personalSkillVersionQueryState.value.status === 'error'
    || personalSkillVersionMismatch.value
    || personalSkillSyncState.value.status === 'pending'
    || personalSkillSyncState.value.status === 'error'
    || personalSkillSyncState.value.status === 'success'),
))

const RIGHT_PANEL_KEY = 'nexum.session.rightPanel'
const TERMINAL_WIDTH_KEY = 'nexum.session.terminalWidth'
const TERMINAL_DEFAULT_WIDTH = 704
const TERMINAL_MIN_WIDTH = 352
// Element Plus 抽屉共用自动递增 z-index；详情抽屉在顶栏后打开时也会排在编辑器之上
const WORKSPACE_DRAWER_Z_INDEX = 3200
const editorOpen = shallowRef(Boolean(route.query.editor))
watch(() => route.query.editor, (value) => {
  if (value) editorOpen.value = true
})
const workspaceDrawerOpen = shallowRef(false)
const versionDrawerOpen = shallowRef(false)
const shareDrawerOpen = shallowRef(false)
const contextMenu = shallowRef<{ workspaceId: string; x: number; y: number } | null>(null)
const renameWorkspaceId = shallowRef<string | null>(null)
const renameSubmitting = shallowRef(false)
const renameError = shallowRef('')

const currentWorkspace = computed(() => workspaceStore.getWorkspaceById(workspaceId.value))
const shareScope = computed<ArticleShareScope | null>(() => workspaceId.value
  ? { type: 'workspace', id: workspaceId.value }
  : null)


function openWorkspaceDrawer(): void {
  if (!workspaceStore.workspaceState.length) void workspaceStore.loadWorkspaces()
  workspaceDrawerOpen.value = true
  versionDrawerOpen.value = false
}

/**
 * 关闭工作区详情抽屉及其可能打开的版本抽屉。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function closeWorkspaceDrawer(): void {
  workspaceDrawerOpen.value = false
  versionDrawerOpen.value = false
}

/** 打开当前工作区会话的共享地址抽屉；列表只在抽屉挂载后查询。 */
function openShareDrawer(): void {
  if (shareScope.value) shareDrawerOpen.value = true
}

function closeShareDrawer(): void {
  shareDrawerOpen.value = false
}

/**
 * 打开当前会话工作区的版本管理抽屉。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function openVersionDrawer(): void {
  editorOpen.value = true
  versionDrawerOpen.value = true
}

/**
 * 记录工作区标签右键菜单的目标和位置。
 *
 * @param payload 右键菜单目标和视口坐标
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function openWorkspaceContextMenu(payload: { workspaceId: string; x: number; y: number }): void {
  contextMenu.value = payload
}

/**
 * 关闭工作区标签右键菜单。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function closeWorkspaceContextMenu(): void {
  contextMenu.value = null
}

/**
 * 从右键菜单打开指定工作区的重命名弹窗。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function openRenameFromWorkspaceContextMenu(): void {
  const targetWorkspaceId = contextMenu.value?.workspaceId
  closeWorkspaceContextMenu()
  if (!targetWorkspaceId) {
    // 菜单已被外部事件关闭时不创建空目标弹窗。
    return
  }
  renameWorkspaceId.value = targetWorkspaceId
  renameError.value = ''
}

/**
 * 关闭工作区重命名弹窗。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function closeRenameDialog(): void {
  if (renameSubmitting.value) {
    // 提交中的弹窗必须保留，避免用户误以为请求已取消。
    return
  }
  renameWorkspaceId.value = null
  renameError.value = ''
}

/**
 * 提交工作区名称并在服务端确认后关闭弹窗。
 *
 * @param name 用户输入的新名称
 * @return 重命名请求完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
async function confirmRename(name: string): Promise<void> {
  const targetWorkspaceId = renameWorkspaceId.value
  if (!targetWorkspaceId || renameSubmitting.value) {
    // 没有目标或已有请求时忽略重复触发。
    return
  }
  renameSubmitting.value = true
  renameError.value = ''
  try {
    await workspaceStore.renameWorkspace(targetWorkspaceId, name)
    renameWorkspaceId.value = null
  } catch (error) {
    renameError.value = error instanceof Error ? error.message : t('ws.renameFailed')
  } finally {
    renameSubmitting.value = false
  }
}

/**
 * 关闭页面瞬态右键菜单。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function handleWindowPointerDown(): void {
  closeWorkspaceContextMenu()
}

/**
 * 使用 Escape 关闭页面瞬态右键菜单。
 *
 * @param event 键盘事件
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
function handleWindowKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') {
    // Escape 只关闭右键菜单，重命名弹窗沿用自身的提交保护。
    closeWorkspaceContextMenu()
  }
}
const rightOpen = shallowRef(window.localStorage.getItem(RIGHT_PANEL_KEY) === 'expanded')
const terminalMounted = shallowRef(rightOpen.value)
const terminalWidth = shallowRef(clampTerminalWidth(Number(window.localStorage.getItem(TERMINAL_WIDTH_KEY)) || TERMINAL_DEFAULT_WIDTH))
const isResizingTerminal = shallowRef(false)
watch(rightOpen, (open) => {
  window.localStorage.setItem(RIGHT_PANEL_KEY, open ? 'expanded' : 'collapsed')
  if (open) terminalMounted.value = true
})

function clampTerminalWidth(width: number): number {
  if (!Number.isFinite(width)) return TERMINAL_DEFAULT_WIDTH
  return Math.round(Math.min(Math.max(width, TERMINAL_MIN_WIDTH), window.innerWidth * 0.94))
}

function startTerminalResize(event: PointerEvent): void {
  event.preventDefault()
  isResizingTerminal.value = true
  document.body.style.userSelect = 'none'
  const onMove = (move: PointerEvent) => {
    terminalWidth.value = clampTerminalWidth(window.innerWidth - move.clientX)
  }
  const onUp = () => {
    isResizingTerminal.value = false
    document.body.style.userSelect = ''
    window.localStorage.setItem(TERMINAL_WIDTH_KEY, String(terminalWidth.value))
    window.removeEventListener('pointermove', onMove)
  }
  window.addEventListener('pointermove', onMove)
  window.addEventListener('pointerup', onUp, { once: true })
}

function resetTerminalWidth(): void {
  terminalWidth.value = clampTerminalWidth(TERMINAL_DEFAULT_WIDTH)
  window.localStorage.setItem(TERMINAL_WIDTH_KEY, String(terminalWidth.value))
}

function createNotifyingSessionAdapter(id: string): ChatProtocolAdapter {
  return withSourcePreparationEvents(
    withChatCompletionNotification(createSessionNexumAdapter(id), {
      title: () => currentWorkspace.value?.name || t('route.cloudSession'),
    }),
    () => { void reconcileSourcePreparation(id, true) },
  )
}

/**
 * 仅清理本工作区页面注册的前台目标，避免旧请求覆盖新路由。
 *
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function clearRuntimeTarget(): void {
  if (runtimeKey && sessionRuntime.activeTarget.value?.key === runtimeKey) sessionRuntime.deactivate()
  runtimeKey = ''
}

/**
 * 将已解析的工作区会话绑定到共享聊天运行时。
 *
 * @param binding 当前工作区的会话绑定
 * @param adapter 当前工作区的聊天协议适配器
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
function activateRuntimeTarget(binding: SessionBindingRecord, adapter: ChatProtocolAdapter): void {
  runtimeKey = `workspace:${binding.workspaceId}`
  sessionRuntime.activate({
    key: runtimeKey,
    sessionId: binding.sessionId,
    adapter,
    slotSelector: '#session-runtime-slot',
    title: t('sn.mainChat'),
    readOnly: false,
  })
}

async function syncPersonalSkills(): Promise<void> {
  if (!sessionBinding.value || sessionBinding.value.status === 'ARCHIVED' || personalSkillSyncState.value.status === 'pending') return
  const targetWorkspaceId = workspaceId.value
  personalSkillSyncState.value = { status: 'pending', error: '' }
  try {
    const result = await syncWorkspacePersonalSkillsRequest(targetWorkspaceId)
    if (targetWorkspaceId !== workspaceId.value || !sessionBinding.value) return
    sessionBinding.value = { ...sessionBinding.value, personalSkillVersion: result.skillVersion }
    marketplaceStore.markPersonalSkillsSynced(result.skillVersion)
    personalSkillSyncState.value = { status: 'success', error: '' }
    scheduleSkillSyncReload()
  } catch (error) {
    if (targetWorkspaceId === workspaceId.value) {
      personalSkillSyncState.value = {
        status: 'error',
        error: error instanceof Error ? error.message : t('session.personalSkillSyncFailed'),
      }
    }
  }
}

async function refreshPersonalSkillVersion(targetWorkspaceId = workspaceId.value): Promise<void> {
  if (!targetWorkspaceId || sessionBinding.value?.status === 'ARCHIVED') {
    // 归档或缺少目标工作区时不查询个人 Skill 版本。
    return
  }
  const requestId = ++personalSkillVersionQuerySerial
  personalSkillVersionQueryState.value = { status: 'pending', error: '' }
  try {
    const user = await authStore.refreshCurrentUser()
    if (requestId !== personalSkillVersionQuerySerial || targetWorkspaceId !== workspaceId.value) {
      // 旧工作区的查询结果不得覆盖当前路由目标。
      return
    }
    marketplaceStore.setPersonalSkillVersion(user.personalSkillVersion ?? 0)
    personalSkillVersionQueryState.value = { status: 'success', error: '' }
  } catch (error) {
    if (requestId !== personalSkillVersionQuerySerial || targetWorkspaceId !== workspaceId.value) {
      // 旧工作区的错误也不得污染当前目标。
      return
    }
    personalSkillVersionQueryState.value = {
      status: 'error',
      error: error instanceof Error ? error.message : t('session.personalSkillVersionQueryFailed'),
    }
  }
}

function canRetrySourceRepository(repository: SourcePreparationRepository): boolean {
  return repository.status === 'FAILED' && repository.retryable !== false
}

function sourceRepositoryStatusClass(repository: SourcePreparationRepository): string {
  const status = (repository.status || 'PENDING').toLowerCase()
  return `is-${status}`
}

function sourceRepositoryStatusText(repository: SourcePreparationRepository): string {
  if (repository.status === 'READY') return t('sn.sourcePreparationReady')
  if (repository.status === 'PROCESSING') return t('sn.sourcePreparationProcessing')
  if (repository.status === 'FAILED') return repository.errorMessage || t('sn.sourcePreparationFailed')
  return t('sn.sourcePreparationPending')
}

async function reconcileSourcePreparation(targetWorkspaceId: string, failMissingProcessing: boolean): Promise<void> {
  const pending = readSourcePreparation(targetWorkspaceId)
  if (!pending?.repositories?.length || sessionBinding.value?.status === 'ARCHIVED') {
    if (targetWorkspaceId === workspaceId.value) sourcePreparation.value = pending
    return
  }
  try {
    const snapshot = await getCodingWorkspace(targetWorkspaceId)
    if (targetWorkspaceId !== workspaceId.value) return
    sourcePreparation.value = reconcileSourcePreparationFromFiles(targetWorkspaceId, snapshot.files, { failMissingProcessing })
  } catch {
    if (targetWorkspaceId === workspaceId.value) sourcePreparation.value = readSourcePreparation(targetWorkspaceId)
  }
}

/**
 * 判断共享运行时中的前台目标是否仍属于本工作台上次激活的工作区。
 *
 * @returns 属于本工作台目标时为 true，外部路由遗留目标为 false
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function hasOwnForegroundTarget(): boolean {
  const activeKey = sessionRuntime.activeTarget.value?.key
  return Boolean(runtimeKey) && activeKey === runtimeKey
}

/**
 * 为当前工作区激活已就绪绑定对应的前台聊天适配器。
 *
 * @param binding 已解析的会话绑定
 * @param targetWorkspaceId 目标工作区标识
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function activateWorkspaceChat(binding: SessionBindingRecord, targetWorkspaceId: string): void {
  if (!sessionAdapter.value && useApiSession) sessionAdapter.value = createNotifyingSessionAdapter(targetWorkspaceId)
  if (!sessionAdapter.value) return
  activateRuntimeTarget(binding, sessionAdapter.value)
  // 聊天目标已就绪即可交互，后续源码预置使用自己的局部状态表达进度
  sessionLoading.value = false
}

/**
 * 应用已通过序号校验的工作区绑定，并执行非阻塞的来源预置校准。
 *
 * @param binding 已解析的会话绑定
 * @param targetWorkspaceId 目标工作区标识
 * @param requestId 本次加载请求序号
 * @return 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
async function applySessionBinding(binding: SessionBindingRecord, targetWorkspaceId: string, requestId: number): Promise<void> {
  sessionBinding.value = binding
  sourcePreparation.value = readSourcePreparation(targetWorkspaceId)
  if (binding.status === 'ARCHIVED') {
    // 归档会话不能交互，释放前台运行时并展示恢复入口
    sessionRuntime.deactivate()
    runtimeKey = ''
    sessionAdapter.value = null
    return
  }
  activateWorkspaceChat(binding, targetWorkspaceId)
  ensureSourcePreparation(targetWorkspaceId, binding.repositories)
  await reconcileSourcePreparation(targetWorkspaceId, false)
  await sendInitialSourcePreparation(targetWorkspaceId, binding, requestId)
  if (requestId === sessionRequestSerial) sourcePreparation.value = readSourcePreparation(targetWorkspaceId)
}

/**
 * 准备一次会话绑定恢复请求的前台保留/清理策略与局部状态。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
function prepareSessionLoadState(): void {
  if (!hasOwnForegroundTarget()) {
    // 外部路由遗留的前台目标先清理；本工作台自己的旧目标保留在遮罩与 inert 下待原子替换
    sessionRuntime.deactivate()
    runtimeKey = ''
    sessionAdapter.value = null
  }
  sessionLoading.value = true
  sessionError.value = ''
  personalSkillSyncState.value = { status: 'idle', error: '' }
  sourcePreparationError.value = ''
}

/**
 * 加载并恢复当前工作区的会话绑定。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
async function loadSession(): Promise<void> {
  const targetWorkspaceId = workspaceId.value
  if (!targetWorkspaceId) return
  const requestId = ++sessionRequestSerial
  prepareSessionLoadState()
  try {
    const binding = await getSessionBindingRequest(targetWorkspaceId)
    if (requestId === sessionRequestSerial && targetWorkspaceId === workspaceId.value) {
      await applySessionBinding(binding, targetWorkspaceId, requestId)
      if (binding.status !== 'ARCHIVED') await refreshPersonalSkillVersion(targetWorkspaceId)
    }
  } catch (error) {
    // 仅最新请求且仍是当前工作区时展示恢复失败，保留遮罩防止误操作旧聊天
    if (requestId === sessionRequestSerial && targetWorkspaceId === workspaceId.value) {
      sessionError.value = error instanceof Error ? error.message : t('sn.restoreFailed')
    }
  } finally {
    if (requestId === sessionRequestSerial) sessionLoading.value = false
  }
}

async function sendInitialSourcePreparation(
  targetWorkspaceId: string,
  binding: SessionBindingRecord,
  requestId: number,
): Promise<void> {
  if (!useApiSession || binding.status === 'ARCHIVED' || sourcePreparationSending.value === targetWorkspaceId) return
  const adapter = sessionAdapter.value
  if (!adapter || requestId !== sessionRequestSerial || targetWorkspaceId !== workspaceId.value) return
  sourcePreparationSending.value = targetWorkspaceId
  try {
    await sendStoredSourcePreparation(targetWorkspaceId, binding.sessionId, (input) => adapter.sendMessage(input))
  } catch {
    markSourcePreparationSendFailure(targetWorkspaceId)
    if (targetWorkspaceId === workspaceId.value) sourcePreparationError.value = t('sn.sourcePreparationSendFailed')
  } finally {
    if (sourcePreparationSending.value === targetWorkspaceId) sourcePreparationSending.value = null
    if (targetWorkspaceId === workspaceId.value) sourcePreparation.value = readSourcePreparation(targetWorkspaceId)
  }
}

async function retrySourcePreparation(directoryName?: string): Promise<void> {
  const adapter = sessionAdapter.value
  if (!sessionBinding.value || !adapter || sourcePreparationRetrying.value) return
  sourcePreparationRetrying.value = directoryName || 'batch'
  sourcePreparationError.value = ''
  try {
    await retryFailedSourcePreparation(
      workspaceId.value,
      sessionBinding.value.sessionId,
      (input) => adapter.sendMessage(input),
      directoryName ? [directoryName] : undefined,
    )
  } catch (error) {
    sourcePreparationError.value = error instanceof Error ? error.message : t('sn.sourcePreparationFailed')
  } finally {
    sourcePreparationRetrying.value = null
    sourcePreparation.value = readSourcePreparation(workspaceId.value)
  }
}

async function restoreSession(): Promise<void> {
  if (restoreLoading.value) return
  restoreLoading.value = true
  sessionError.value = ''
  try {
    sessionBinding.value = await restoreSessionRequest(workspaceId.value)
    await loadSession()
  } catch (error) {
    sessionError.value = error instanceof Error ? error.message : t('sn.restoreFailed')
  } finally {
    restoreLoading.value = false
  }
}

watch(workspaceId, (id, previousId) => {
  cancelSkillSyncReload()
  if (!id) return
  if (id !== previousId) {
    shareDrawerOpen.value = false
    closeWorkspaceContextMenu()
    renameWorkspaceId.value = null
    renameError.value = ''
    sessionBinding.value = null
    sessionAdapter.value = null
    sessionError.value = ''
    personalSkillSyncState.value = { status: 'idle', error: '' }
    personalSkillVersionQueryState.value = { status: 'idle', error: '' }
    sourcePreparation.value = null
    sourcePreparationError.value = ''
    sourcePreparationRetrying.value = null
  }
  void loadSession()
}, { immediate: true })

onMounted(() => {
  window.addEventListener('pointerdown', handleWindowPointerDown)
  window.addEventListener('keydown', handleWindowKeydown)
})

onBeforeUnmount(() => {
  sessionRequestSerial += 1
  personalSkillVersionQuerySerial += 1
  window.removeEventListener('pointerdown', handleWindowPointerDown)
  window.removeEventListener('keydown', handleWindowKeydown)
})

async function archiveSession(): Promise<void> {
  if (!sessionBinding.value || sessionBinding.value.status === 'ARCHIVED' || archiveLoading.value) return
  try {
    await ElMessageBox.confirm(
      t('sn.archiveDesc'),
      t('sn.archiveTitle'),
      { type: 'warning', confirmButtonText: t('sn.confirmArchive'), cancelButtonText: t('common.cancel') },
    )
  } catch { return }
  archiveLoading.value = true
  sessionError.value = ''
  try {
    sessionBinding.value = await archiveSessionRequest(workspaceId.value)
    clearRuntimeTarget()
    sessionAdapter.value = null
  } catch (error) {
    sessionError.value = error instanceof Error ? error.message : t('sn.archiveFailed')
  } finally {
    archiveLoading.value = false
  }
}
</script>

<template>
  <div v-if="workspaceId" class="session-workbench">
    <header class="session-topbar" :aria-label="t('sn.topbarAria')">
      <RouterLink class="session-topbar__back" to="/projects">{{ t('pj.backToProject') }}</RouterLink>
      <h1 data-testid="session-title">{{ t('sn.title', { name: currentWorkspace?.name || t('cd.unknownWorkspace') }) }}</h1>
      <span class="session-topbar__badge">{{ t('sn.wsBadge', { id: workspaceId }) }}</span>
      <span class="session-topbar__spacer" />
      <span class="session-topbar__meta">
        <span class="status-mark" aria-hidden="true"></span>
        {{ t('sn.persisted') }}
        <template v-if="sessionBinding">· {{ sessionBinding.sessionId.slice(0, 8) }}…</template>
      </span>
      <button
        class="session-topbar__toggle"
        :class="{ 'session-topbar__toggle--on': rightOpen }"
        type="button"
        data-testid="toggle-terminal"
        :aria-pressed="rightOpen"
        @click="rightOpen = !rightOpen"
      >⌨ 终端</button>
      <button
        class="session-topbar__toggle"
        :class="{ 'session-topbar__toggle--on': editorOpen }"
        type="button"
        data-testid="toggle-editor"
        :aria-pressed="editorOpen"
        @click="editorOpen = !editorOpen"
      >{{ t('sn.editor') }}</button>
      <button
        class="session-topbar__toggle"
        type="button"
        data-testid="session-detail-entry"
        @click="openWorkspaceDrawer"
      >{{ t('ws.detail') }}</button>
      <button
        class="session-topbar__toggle"
        type="button"
        data-testid="session-share-entry"
        :disabled="!shareScope"
        @click="openShareDrawer"
      >↗ {{ t('share.title') }}</button>
      <button
        v-if="sessionBinding"
        class="session-topbar__archive"
        type="button"
        :disabled="archiveLoading || sessionBinding.status === 'ARCHIVED'"
        @click="archiveSession"
      >
        {{ sessionBinding.status === 'ARCHIVED' ? t('pj.archived') : (archiveLoading ? t('sn.archiving') : t('sn.archive')) }}
      </button>
    </header>

    <section v-if="shouldShowPersonalSkillSync" class="session-feedback session-feedback--skill" data-testid="workspace-skill-sync" role="status" aria-live="polite" :aria-busy="personalSkillSyncState.status === 'pending'">
      <strong v-if="personalSkillVersionQueryState.status === 'error'">{{ t('session.personalSkillVersionQueryFailed') }}</strong>
      <strong v-else-if="personalSkillSyncState.status === 'pending'">{{ t('session.personalSkillSyncing') }}</strong>
      <strong v-else-if="personalSkillSyncState.status === 'error'">{{ t('session.personalSkillSyncFailed') }}</strong>
      <strong v-else-if="personalSkillSyncState.status === 'success'">{{ t('session.personalSkillSyncSuccess') }}</strong>
      <strong v-else>{{ t('session.personalSkillVersionChanged') }}</strong>
      <span v-if="personalSkillVersionQueryState.status === 'error'">：{{ personalSkillVersionQueryState.error }}</span>
      <span v-else-if="personalSkillSyncState.status === 'error'">：{{ personalSkillSyncState.error }}</span>
      <span v-else-if="personalSkillSyncState.status === 'success'">：{{ t('session.personalSkillRefreshHint') }}</span>
      <span v-else>{{ t('session.personalSkillVersionChangedHint') }}</span>
      <button v-if="personalSkillSyncState.status === 'success' && personalSkillVersionQueryState.status !== 'error'" type="button" data-testid="workspace-skill-refresh" @click="reloadCurrentPage">{{ t('session.personalSkillRefreshPage') }}</button>
      <button v-else type="button" :disabled="personalSkillSyncState.status === 'pending'" @click="personalSkillVersionQueryState.status === 'error' ? refreshPersonalSkillVersion() : syncPersonalSkills()">
        {{ personalSkillVersionQueryState.status === 'error' ? t('session.personalSkillVersionQueryRetry') : (personalSkillSyncState.status === 'error' ? t('session.personalSkillSyncRetry') : t('session.personalSkillSyncNow')) }}
      </button>
    </section>
    <p v-else-if="sessionLoading" class="session-feedback" role="status">{{ t('sn.restoring') }}</p>
    <p v-else-if="sessionError" class="session-feedback session-feedback--error" role="alert">{{ sessionError }} <button type="button" @click="loadSession">{{ t('sn.retryRestore') }}</button></p>
    <p v-else-if="sessionBinding?.status === 'ARCHIVED'" class="session-feedback" role="status">{{ t('sn.archivedReadonly') }}</p>
    <section v-if="sourcePreparationRepositories.length && sourcePreparationSessionActive && sourcePreparationHasPending" class="source-preparation" data-testid="source-preparation-status" aria-live="polite">
      <div class="source-preparation__heading">
        <div class="source-preparation__lead">
          <span class="source-preparation__icon" aria-hidden="true">
            <ElIcon :size="17"><FolderOpened /></ElIcon>
          </span>
          <div>
            <div class="source-preparation__title-row">
              <strong>{{ t('sn.sourcePreparationTitle') }}</strong>
              <span class="source-preparation__progress">{{ t('sn.sourcePreparationProgress', { done: sourcePreparationReadyCount, total: sourcePreparationRepositories.length }) }}</span>
            </div>
            <p>{{ t('sn.sourcePreparationHint') }}</p>
          </div>
        </div>
        <ElButton
          v-if="sourcePreparationCanRetry"
          size="small"
          type="primary"
          plain
          :loading="sourcePreparationRetrying === 'batch'"
          :disabled="Boolean(sourcePreparationRetrying) || Boolean(sourcePreparationSending)"
          data-testid="retry-source-preparation"
          @click="retrySourcePreparation()"
        >
          {{ sourcePreparationRetrying === 'batch' ? t('sn.sourcePreparationRetrying') : t('sn.sourcePreparationRetry') }}
        </ElButton>
      </div>
      <ul class="source-preparation__list">
        <li v-for="repository in sourcePreparationRepositories" :key="repository.directoryName" class="source-preparation__item">
          <div class="source-preparation__repo">
            <code>{{ repository.directoryName }}</code>
            <span class="source-preparation__branch">{{ repository.branch }}</span>
          </div>
          <div class="source-preparation__state">
            <span class="source-preparation__status" :class="sourceRepositoryStatusClass(repository)">{{ sourceRepositoryStatusText(repository) }}</span>
            <ElButton
              v-if="canRetrySourceRepository(repository) && sessionAdapter"
              link
              type="primary"
              size="small"
              :disabled="Boolean(sourcePreparationRetrying) || Boolean(sourcePreparationSending)"
              :loading="sourcePreparationRetrying === repository.directoryName"
              :data-testid="`retry-source-preparation-${repository.directoryName}`"
              @click="retrySourcePreparation(repository.directoryName)"
            >
              {{ t('common.retry') }}
            </ElButton>
          </div>
        </li>
      </ul>
      <p v-if="sourcePreparationError" class="source-preparation__error" role="alert">{{ sourcePreparationError }}</p>
    </section>

    <WorkspaceTabStrip :workspace-id="workspaceId" @contextmenu="openWorkspaceContextMenu" />

    <WorkspaceContextMenu
      v-if="contextMenu"
      :open="true"
      :x="contextMenu.x"
      :y="contextMenu.y"
      :workspace-id="contextMenu.workspaceId"
      @rename="openRenameFromWorkspaceContextMenu"
    />

    <WorkspaceRenameDialog
      :open="Boolean(renameWorkspaceId)"
      :workspace-id="renameWorkspaceId || ''"
      :submitting="renameSubmitting"
      :error="renameError"
      @close="closeRenameDialog"
      @confirm="confirmRename"
    />

    <section class="session-layout" :aria-label="t('sn.layoutAria')">
      <div class="chat-column">
        <div class="session-runtime-frame">
          <div
            v-if="useApiSession"
            id="session-runtime-slot"
            class="session-runtime-slot"
            :inert="isRuntimeBlocked"
            data-testid="session-runtime-slot"
          ></div>
          <div v-if="useApiSession && hasRuntimeMask" class="session-runtime-mask" data-testid="session-runtime-mask" aria-hidden="true"></div>
          <div v-else-if="sessionBinding?.status === 'ARCHIVED'" class="session-archived" :class="{ 'session-archived--overlay': useApiSession }" data-testid="session-archived" role="status">
            <span class="session-archived__icon" aria-hidden="true">🗄</span>
            <strong>{{ t('session.archivedTitle') }}</strong>
            <p>{{ t('sn.archivedDesc') }}</p>
            <ElButton type="primary" :loading="restoreLoading" :disabled="restoreLoading" data-testid="restore-session" @click="restoreSession">
              {{ restoreLoading ? t('ws.snapshotRestoring') : t('sn.restore') }}
            </ElButton>
          </div>
          <AgentPanel v-else-if="!useApiSession" :workspace-id="workspaceId" />
        </div>
      </div>

      <WorkspaceDrawer
        v-if="workspaceDrawerOpen"
        :workspace-id="workspaceId"
        :z-index="WORKSPACE_DRAWER_Z_INDEX"
        @close="closeWorkspaceDrawer"
        @deleted="closeWorkspaceDrawer"
      />

      <SessionShareLinksDrawer
        v-if="shareDrawerOpen && shareScope"
        :key="`${shareScope.type}:${shareScope.id}`"
        :scope="shareScope"
        @close="closeShareDrawer"
      />

      <WorkspaceVersionDrawer
        v-if="versionDrawerOpen"
        :workspace-id="workspaceId"
        over-editor
        @close="versionDrawerOpen = false"
      />

      <WorkspaceEditorDrawer
        v-if="workspaceId"
        v-model="editorOpen"
        :workspace-id="workspaceId"
        @open-versions="openVersionDrawer"
      />

      <Transition name="terminal-drawer">
        <aside
          v-show="rightOpen"
          class="terminal-panel"
          :class="{ 'terminal-panel--resizing': isResizingTerminal }"
          :style="{ width: `${terminalWidth}px` }"
          :aria-label="t('sn.terminalDrawer')"
        >
          <div
            class="terminal-panel__resize"
            role="separator"
            aria-orientation="vertical"
            :aria-label="t('sn.resizeAria')"
            data-testid="terminal-resize-handle"
            @pointerdown="startTerminalResize"
            @dblclick="resetTerminalWidth"
          />
          <div class="panel-heading">
            <h2>{{ t('cd.dockTerminal') }}</h2>
            <button class="panel-heading__collapse" type="button" :aria-label="t('sn.closeTerminal')" @click="rightOpen = false">{{ t('cd.close') }}</button>
          </div>
          <WorkspaceTerminal v-if="terminalMounted" :workspace-id="workspaceId" />
        </aside>
      </Transition>
    </section>
  </div>
  <section v-else class="session-empty" role="alert">
    <h1>{{ t('sn.notFound') }}</h1>
    <p>{{ t('sn.notFoundDesc') }}</p>
    <RouterLink to="/projects">{{ t('pj.backToList') }}</RouterLink>
  </section>
</template>

<style lang="scss" scoped>
.session-workbench {
  display: flex;
  height: calc(100vh - 8rem);
  min-height: 34rem;
  min-width: 0;
  flex-direction: column;
  gap: 0.4rem;
}

.session-topbar {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  min-height: 2.6rem;
  padding: 0 0.75rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.session-topbar h1 {
  margin: 0;
  color: var(--color-text-primary);
  font-size: 0.95rem;
  letter-spacing: -0.02em;
}

.session-topbar__back {
  color: var(--color-text-muted);
  font-size: 0.72rem;
  text-decoration: none;
  white-space: nowrap;
}

.session-topbar__back:hover { color: var(--color-accent); }

.session-topbar__badge {
  padding: 0.15rem 0.5rem;
  border-radius: var(--radius-pill);
  background: var(--color-fill);
  color: var(--color-text-muted);
  font-size: 0.62rem;
  font-weight: 700;
  white-space: nowrap;
}

.session-topbar__spacer { flex: 1; }

.session-topbar__meta {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  color: var(--color-text-muted);
  font-size: 0.66rem;
  white-space: nowrap;
}

.session-topbar__toggle {
  padding: 0.35rem 0.65rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text-secondary);
  cursor: pointer;
  font-size: 0.7rem;
  font-weight: 700;
  white-space: nowrap;
}

.session-topbar__toggle--on {
  border-color: var(--color-accent-line);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.session-topbar__archive {
  padding: 0.35rem 0.65rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 0.7rem;
  white-space: nowrap;
}

.session-topbar__archive:disabled { cursor: default; opacity: 0.6; }

.status-mark {
  width: 0.45rem;
  height: 0.45rem;
  border-radius: 50%;
  background: var(--color-accent);
  box-shadow: 0 0 0 0.22rem var(--color-accent-soft);
}

.session-feedback {
  margin: 0;
  padding: 0.6rem 0.8rem;
  border: 1px solid var(--color-accent-soft-strong);
  border-radius: var(--radius-sm);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.72rem;
}

.session-feedback--error {
  border-color: var(--color-danger-line);
  background: var(--color-danger-soft);
  color: var(--color-danger);
}

.session-feedback button {
  margin-left: 0.45rem;
  border: 0;
  background: transparent;
  color: inherit;
  cursor: pointer;
  font: inherit;
  font-weight: 800;
  text-decoration: underline;
}

.source-preparation {
  display: grid;
  flex: 0 0 auto;
  gap: 0.7rem;
  padding: 0.85rem 1rem;
  border: 1px solid var(--color-accent-line);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
  box-shadow: var(--shadow-panel);
}

.source-preparation__heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.85rem;
}

.source-preparation__lead {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 0.7rem;
}

.source-preparation__icon {
  display: grid;
  width: 2.1rem;
  height: 2.1rem;
  flex: 0 0 auto;
  place-items: center;
  border-radius: var(--radius-md);
  background: var(--color-accent-soft);
  color: var(--color-accent);
}

.source-preparation__title-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.55rem;
}

.source-preparation__heading strong {
  color: var(--color-text-primary);
  font-size: 0.82rem;
}

.source-preparation__progress {
  padding: 0.1rem 0.45rem;
  border-radius: var(--radius-pill);
  background: var(--color-accent-soft);
  color: var(--color-accent);
  font-size: 0.7rem;
  font-variant-numeric: tabular-nums;
  font-weight: 600;
}

.source-preparation__heading p {
  margin: 0.25rem 0 0;
  color: var(--color-text-muted);
  font-size: 0.74rem;
}

.source-preparation__list {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 16rem), 1fr));
  gap: 0.45rem 0.8rem;
  margin: 0;
  padding: 0.65rem 0 0;
  border-top: 1px solid var(--color-border);
  list-style: none;
}

.source-preparation__item {
  display: flex;
  min-width: 0;
  align-items: center;
  justify-content: space-between;
  gap: 0.6rem;
  padding: 0.45rem 0.6rem;
  border-radius: var(--radius-sm);
  background: var(--color-surface-inset);
}

.source-preparation__repo {
  display: flex;
  min-width: 0;
  align-items: center;
  gap: 0.45rem;
}

.source-preparation__repo code {
  overflow: hidden;
  color: var(--color-text-primary);
  font-family: var(--font-mono);
  font-size: 0.76rem;
  font-weight: 600;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.source-preparation__branch {
  flex: 0 0 auto;
  color: var(--color-text-muted);
  font-size: 0.7rem;
}

.source-preparation__state {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 0.4rem;
}

.source-preparation__status {
  display: inline-flex;
  align-items: center;
  gap: 0.32rem;
  color: var(--color-text-secondary);
  font-size: 0.72rem;
}

.source-preparation__status::before {
  width: 0.4rem;
  height: 0.4rem;
  border-radius: 50%;
  background: currentColor;
  content: '';
}

.source-preparation__status.is-ready { color: var(--color-accent); }
.source-preparation__status.is-processing { color: var(--color-cool); }
.source-preparation__status.is-failed { color: var(--color-danger); }
.source-preparation__status.is-pending { color: var(--color-warning); }

.source-preparation__error {
  margin: 0;
  color: var(--color-danger);
  font-size: 0.74rem;
}

.session-layout {
  display: flex;
  min-height: 0;
  flex: 1;
  gap: 0.75rem;
}

.terminal-panel {
  display: flex;
  min-height: 0;
  flex-direction: column;
  gap: 0.6rem;
  padding: 0.85rem;
  border: 1px solid var(--color-border);
  background: var(--color-surface);
}

/* 终端为右侧抽屉：不占据布局，点击顶部「⌨ 终端」滑出，左缘可拖拽调宽 */
.terminal-panel {
  position: fixed;
  z-index: 30;
  top: 0;
  right: 0;
  bottom: 0;
  width: min(44rem, 94vw);
  border-radius: 0;
  border-right: 0;
  box-shadow: var(--shadow-xl);
}

.terminal-panel--resizing {
  transition: none;
}

.terminal-panel__resize {
  position: absolute;
  z-index: 2;
  top: 0;
  bottom: 0;
  left: -4px;
  width: 10px;
  cursor: col-resize;
  touch-action: none;
}

.terminal-panel__resize::after {
  position: absolute;
  top: 0;
  bottom: 0;
  left: 4px;
  width: 2px;
  background: transparent;
  content: '';
  transition: background 160ms ease;
}

.terminal-panel__resize:hover::after,
.terminal-panel--resizing .terminal-panel__resize::after {
  background: var(--color-accent);
}

.terminal-drawer-enter-active,
.terminal-drawer-leave-active {
  transition: transform 220ms ease, opacity 220ms ease;
}

.terminal-drawer-enter-from,
.terminal-drawer-leave-to {
  opacity: 0.4;
  transform: translateX(100%);
}

.panel-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}

.panel-heading h2 {
  margin: 0;
  color: var(--color-text-muted);
  font-size: 0.62rem;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.panel-heading__collapse {
  border: 0;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
  font-size: 0.68rem;
}

.panel-heading__collapse:hover { color: var(--color-accent); }

.chat-column {
  display: flex;
  min-width: 0;
  min-height: 0;
  flex: 1;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.session-runtime-frame {
  display: flex;
  position: relative;
  min-height: 0;
  flex: 1;
  flex-direction: column;
}

.session-runtime-slot {
  display: flex;
  width: 100%;
  min-height: 0;
  flex: 1;
  flex-direction: column;
}

.session-runtime-mask {
  position: absolute;
  z-index: 2;
  inset: 0;
  background: color-mix(in srgb, var(--color-surface) 88%, transparent);
}

.session-archived--overlay {
  position: absolute;
  z-index: 2;
  inset: 0;
  background: var(--color-surface);
}

.chat-column :deep(.agent-panel),
.chat-column :deep(.agent-chat-surface) {
  height: 100%;
  min-height: 0;
}

.session-archived {
  display: grid;
  flex: 1;
  gap: 0.6rem;
  place-content: center;
  justify-items: center;
  padding: 2rem;
  text-align: center;
}

.session-archived__icon { font-size: 1.8rem; }
.session-archived strong { color: var(--color-text-primary); font-size: 0.95rem; }
.session-archived p { max-width: 24rem; margin: 0; color: var(--color-text-secondary); font-size: 0.76rem; line-height: 1.6; }

.session-empty {
  display: grid;
  gap: 0.75rem;
  align-content: center;
  min-height: 50vh;
  padding: 2rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface);
}

.session-empty h1,
.session-empty p { margin: 0; }
.session-empty h1 { color: var(--color-text-primary); font-size: 1.35rem; }
.session-empty p { color: var(--color-text-secondary); font-size: 0.78rem; }
.session-empty a { color: var(--color-accent); font-size: 0.75rem; }

@media (max-width: 58rem) {
  .session-topbar { flex-wrap: wrap; }
  .session-topbar__meta { display: none; }
}
</style>

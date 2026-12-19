<script setup lang="ts">
import { computed, defineAsyncComponent, onBeforeUnmount, onMounted, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { isHttpApiMode } from '@/api'
import AgentPanel from '@/modules/coding/components/AgentPanel.vue'
import AgentChatSurface from '@/components/chat/AgentChatSurface.vue'
import AppDrawer from '@/components/feedback/AppDrawer.vue'
import WorkspaceTerminal from '../components/WorkspaceTerminal.vue'
import WorkspaceDrawer from '@/modules/workspace/components/WorkspaceDrawer.vue'
import WorkspaceTabStrip from '@/modules/workspace/components/WorkspaceTabStrip.vue'
import WorkspaceCloneDialog from '@/modules/workspace/components/WorkspaceCloneDialog.vue'
import WorkspaceContextMenu from '@/modules/workspace/components/WorkspaceContextMenu.vue'
import WorkspaceRenameDialog from '@/modules/workspace/components/WorkspaceRenameDialog.vue'
import WorkspaceSyncStatusPanel from '@/modules/workspace/components/WorkspaceSyncStatusPanel.vue'
import WorkspaceVersionDrawer from '@/modules/workspace/components/WorkspaceVersionDrawer.vue'
import { useWorkspaceClone } from '@/modules/workspace/useWorkspaceClone'
import { ElButton, ElMessageBox } from 'element-plus'
import { archiveSessionRequest, createSessionNexumAdapter, getSessionBindingRequest, restoreSessionRequest, type SessionBindingRecord } from '../api'
import { sendStoredSourcePreparation } from '../source-preparation'

const route = useRoute()
const router = useRouter()
const workspaceStore = useWorkspaceStore()
// 编辑器抽屉异步加载： Monaco 本体本就走动态 import，抽屉壳也不阻塞会话页首屏
const WorkspaceEditorDrawer = defineAsyncComponent(() => import('@/modules/coding/components/WorkspaceEditorDrawer.vue'))
const cloneFlow = useWorkspaceClone()
const {
  branches: cloneBranches,
  branchesLoading: cloneBranchesLoading,
  branchError: cloneBranchError,
  cloneError,
  confirm: confirmCloneRequest,
  currentBranch: cloneCurrentBranch,
  dialogProjectType,
  isCloning,
  open: openCloneRequest,
  close: closeCloneRequest,
  retryBranches: retryCloneBranchesRequest,
  source: cloneSource,
} = cloneFlow
const workspaceId = computed(() => String(route.params.id ?? ''))
const sessionBinding = shallowRef<SessionBindingRecord | null>(null)
const sessionLoading = shallowRef(false)
const sessionError = shallowRef('')
const archiveLoading = shallowRef(false)
const restoreLoading = shallowRef(false)
const sessionAdapter = shallowRef<ChatProtocolAdapter | null>(null)
const sourcePreparationSending = shallowRef<string | null>(null)
let sessionRequestSerial = 0
const useApiSession = isHttpApiMode

const RIGHT_PANEL_KEY = 'nexum.session.rightPanel'
const TERMINAL_WIDTH_KEY = 'nexum.session.terminalWidth'
const TERMINAL_DEFAULT_WIDTH = 704
const TERMINAL_MIN_WIDTH = 352
const VERSION_DRAWER_Z_INDEX = 46
const resourceOpen = shallowRef(false)
const editorOpen = shallowRef(false)
const workspaceDrawerOpen = shallowRef(false)
const versionDrawerOpen = shallowRef(false)
const contextMenu = shallowRef<{ workspaceId: string; x: number; y: number } | null>(null)
const renameWorkspaceId = shallowRef<string | null>(null)
const renameSubmitting = shallowRef(false)
const renameError = shallowRef('')
const currentWorkspace = computed(() => workspaceStore.getWorkspaceById(workspaceId.value))
const contextMenuWorkspaceName = computed(() => {
  const workspace = contextMenu.value ? workspaceStore.getWorkspaceById(contextMenu.value.workspaceId) : undefined
  return workspace?.name ?? '工作区'
})

function openWorkspaceDrawer(): void {
  if (!workspaceStore.workspaceState.length) void workspaceStore.loadWorkspaces()
  workspaceDrawerOpen.value = true
  resourceOpen.value = false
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

/**
 * 打开当前会话工作区的版本管理抽屉。
 *
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function openVersionDrawer(): void {
  versionDrawerOpen.value = true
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

const resourceSlots = [
  { key: 'references', icon: '📁', label: 'references/', detail: '需求与资料' },
  { key: 'artifacts', icon: '🗂️', label: 'artifacts/', detail: '阶段产物' },
  { key: 'git', icon: '⎇', label: 'git/', detail: '代码工作树（可选）' },
]

async function loadSession(): Promise<void> {
  const targetWorkspaceId = workspaceId.value
  if (!targetWorkspaceId) return
  const requestId = ++sessionRequestSerial
  sessionLoading.value = true
  sessionError.value = ''
  try {
    const binding = await getSessionBindingRequest(targetWorkspaceId)
    if (requestId !== sessionRequestSerial || targetWorkspaceId !== workspaceId.value) return
    sessionBinding.value = binding
    sessionAdapter.value = useApiSession ? createSessionNexumAdapter(targetWorkspaceId) : null
    await sendInitialSourcePreparation(targetWorkspaceId, binding, requestId)
  } catch (error) {
    if (requestId === sessionRequestSerial && targetWorkspaceId === workspaceId.value) {
      sessionError.value = error instanceof Error ? error.message : '会话恢复失败，请重试。'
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
  } finally {
    if (sourcePreparationSending.value === targetWorkspaceId) sourcePreparationSending.value = null
  }
}

function openWorkspaceContextMenu(payload: { workspaceId: string; x: number; y: number }): void {
  contextMenu.value = payload
}

function closeWorkspaceContextMenu(): void {
  contextMenu.value = null
}

function openRenameFromWorkspaceContextMenu(): void {
  const workspaceIdToRename = contextMenu.value?.workspaceId
  closeWorkspaceContextMenu()
  if (!workspaceIdToRename) return
  renameWorkspaceId.value = workspaceIdToRename
  renameError.value = ''
}

function closeRenameDialog(): void {
  if (renameSubmitting.value) return
  renameWorkspaceId.value = null
  renameError.value = ''
}

async function confirmRename(name: string): Promise<void> {
  const workspaceIdToRename = renameWorkspaceId.value
  if (!workspaceIdToRename || renameSubmitting.value) return
  renameSubmitting.value = true
  renameError.value = ''
  try {
    await workspaceStore.renameWorkspace(workspaceIdToRename, name)
    renameWorkspaceId.value = null
  } catch (error) {
    renameError.value = error instanceof Error ? error.message : '工作区重命名失败，请重试。'
  } finally {
    renameSubmitting.value = false
  }
}

async function cloneFromWorkspaceContextMenu(): Promise<void> {
  const workspaceIdToClone = contextMenu.value?.workspaceId
  closeWorkspaceContextMenu()
  if (workspaceIdToClone) await openCloneRequest(workspaceIdToClone)
}

function handleWindowPointerDown(): void {
  closeWorkspaceContextMenu()
}

function handleWindowKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') closeWorkspaceContextMenu()
}

function closeClone(): void {
  closeCloneRequest()
}

function retryCloneBranches(): void {
  void retryCloneBranchesRequest()
}

async function confirmClone(payload: { name: string; branch?: string }): Promise<void> {
  try {
    const clone = await confirmCloneRequest(payload)
    if (clone) await router.push(`/workspaces/${clone.id}/session`)
  } catch {
    // 克隆错误由共享流程保留在当前表单状态中。
  }
}

async function restoreSession(): Promise<void> {
  if (restoreLoading.value) return
  restoreLoading.value = true
  sessionError.value = ''
  try {
    sessionBinding.value = await restoreSessionRequest(workspaceId.value)
    sessionAdapter.value = useApiSession ? createSessionNexumAdapter(workspaceId.value) : null
  } catch (error) {
    sessionError.value = error instanceof Error ? error.message : '会话恢复失败，请重试。'
  } finally {
    restoreLoading.value = false
  }
}

watch(workspaceId, (id, previousId) => {
  if (!id) return
  if (id !== previousId) {
    sessionBinding.value = null
    sessionAdapter.value = null
    sessionError.value = ''
    closeWorkspaceContextMenu()
    closeCloneRequest()
    closeRenameDialog()
  }
  void loadSession()
}, { immediate: true })

onMounted(() => {
  window.addEventListener('pointerdown', handleWindowPointerDown)
  window.addEventListener('keydown', handleWindowKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('pointerdown', handleWindowPointerDown)
  window.removeEventListener('keydown', handleWindowKeydown)
})

async function archiveSession(): Promise<void> {
  if (!sessionBinding.value || sessionBinding.value.status === 'ARCHIVED' || archiveLoading.value) return
  try {
    await ElMessageBox.confirm(
      '归档后会话进入只读状态，Agent 桥接将拒绝新的读写操作。确认归档当前会话？',
      '确认归档会话？',
      { type: 'warning', confirmButtonText: '确认归档', cancelButtonText: '取消' },
    )
  } catch { return }
  archiveLoading.value = true
  sessionError.value = ''
  try {
    sessionBinding.value = await archiveSessionRequest(workspaceId.value)
  } catch (error) {
    sessionError.value = error instanceof Error ? error.message : '会话归档失败，请重试。'
  } finally {
    archiveLoading.value = false
  }
}
</script>

<template>
  <div v-if="workspaceId" class="session-workbench">
    <header class="session-topbar" aria-label="会话信息">
      <RouterLink class="session-topbar__back" to="/projects">← 返回项目</RouterLink>
      <h1 data-testid="session-title">云端会话 · {{ currentWorkspace?.name || '未知工作区' }}</h1>
      <span class="session-topbar__badge">工作区 {{ workspaceId }}</span>
      <span class="session-topbar__spacer" />
      <span class="session-topbar__meta">
        <span class="status-mark" aria-hidden="true"></span>
        服务端持久化
        <template v-if="sessionBinding">· {{ sessionBinding.sessionId.slice(0, 8) }}…</template>
      </span>
      <button
        class="session-topbar__toggle"
        :class="{ 'session-topbar__toggle--on': resourceOpen }"
        type="button"
        data-testid="toggle-resources"
        :aria-pressed="resourceOpen"
        @click="resourceOpen = !resourceOpen"
      >📁 资源</button>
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
      >✎ 编辑器</button>
      <button
        v-if="sessionBinding"
        class="session-topbar__archive"
        type="button"
        :disabled="archiveLoading || sessionBinding.status === 'ARCHIVED'"
        @click="archiveSession"
      >
        {{ sessionBinding.status === 'ARCHIVED' ? '已归档' : (archiveLoading ? '归档中…' : '归档会话') }}
      </button>
    </header>

    <p v-if="sessionLoading" class="session-feedback" role="status">正在从服务端恢复会话…</p>
    <p v-else-if="sessionError" class="session-feedback session-feedback--error" role="alert">{{ sessionError }} <button type="button" @click="loadSession">重试恢复</button></p>
    <p v-else-if="sessionBinding?.status === 'ARCHIVED'" class="session-feedback" role="status">该会话已归档，只读保留历史消息。</p>

    <WorkspaceTabStrip :workspace-id="workspaceId" @contextmenu="openWorkspaceContextMenu" />

    <WorkspaceContextMenu
      v-if="contextMenu"
      :open="true"
      :x="contextMenu.x"
      :y="contextMenu.y"
      :workspace-name="contextMenuWorkspaceName"
      @rename="openRenameFromWorkspaceContextMenu"
      @clone="cloneFromWorkspaceContextMenu"
      @close="closeWorkspaceContextMenu"
    />

    <WorkspaceRenameDialog
      :open="Boolean(renameWorkspaceId)"
      :workspace-id="renameWorkspaceId || ''"
      :submitting="renameSubmitting"
      :error="renameError"
      @close="closeRenameDialog"
      @confirm="confirmRename"
    />

    <WorkspaceCloneDialog
      :open="Boolean(cloneSource)"
      :workspace-name="cloneSource?.name || ''"
      :project-type="dialogProjectType"
      :current-branch="cloneCurrentBranch"
      :branches="cloneBranches"
      :branches-loading="cloneBranchesLoading"
      :branch-error="cloneBranchError"
      :error="cloneError"
      :submitting="isCloning"
      @close="closeClone"
      @confirm="confirmClone"
      @retry-branches="retryCloneBranches"
    />

    <section class="session-layout" aria-label="云端工作台">
      <div class="chat-column">
        <AgentChatSurface
          v-if="useApiSession && sessionBinding && sessionBinding.status !== 'ARCHIVED'"
          :key="sessionBinding.sessionId"
          :session-id="sessionBinding.sessionId"
          :adapter="sessionAdapter || undefined"
          title="云端主会话"
        />
        <div v-else-if="sessionBinding?.status === 'ARCHIVED'" class="session-archived" data-testid="session-archived" role="status">
          <span class="session-archived__icon" aria-hidden="true">🗄</span>
          <strong>会话已归档</strong>
          <p>归档后会话只读，Agent 桥接已拒绝新的读写。恢复后可继续对话，历史消息不受影响。</p>
          <ElButton type="primary" :loading="restoreLoading" :disabled="restoreLoading" data-testid="restore-session" @click="restoreSession">
            {{ restoreLoading ? '恢复中…' : '恢复会话' }}
          </ElButton>
        </div>
        <AgentPanel v-else :workspace-id="workspaceId" />
      </div>

      <AppDrawer
        v-if="resourceOpen"
        eyebrow="WORKSPACE RESOURCES"
        title="工作区资源"
        width="22rem"
        :z-index="28"
        data-testid="resource-drawer"
        @close="resourceOpen = false"
      >
        <ul class="resource-list">
          <li v-for="resource in resourceSlots" :key="resource.key" class="resource-item">
            <span class="resource-item__icon" aria-hidden="true">{{ resource.icon }}</span>
            <span class="resource-item__body">
              <strong>{{ resource.label }}</strong>
              <small>{{ resource.detail }}</small>
            </span>
            <span class="resource-item__state" aria-hidden="true"></span>
          </li>
        </ul>
        <WorkspaceSyncStatusPanel :workspace-id="workspaceId" @open-versions="openVersionDrawer" />
        <button class="resource-link" type="button" data-testid="open-workspace-drawer" @click="openWorkspaceDrawer">查看工作区详情 →</button>
        <p class="resource-hint">Agent 只能在当前工作区边界内操作；刷新、断线后从服务端恢复。</p>
      </AppDrawer>

      <WorkspaceDrawer
        v-if="workspaceDrawerOpen"
        :workspace-id="workspaceId"
        :z-index="46"
        @close="closeWorkspaceDrawer"
        @deleted="closeWorkspaceDrawer"
      />

      <WorkspaceVersionDrawer
        v-if="versionDrawerOpen"
        :workspace-id="workspaceId"
        :z-index="VERSION_DRAWER_Z_INDEX"
        @close="versionDrawerOpen = false"
      />

      <WorkspaceEditorDrawer v-if="workspaceId" v-model="editorOpen" :workspace-id="workspaceId" />

      <Transition name="terminal-drawer">
        <aside
          v-show="rightOpen"
          class="terminal-panel"
          :class="{ 'terminal-panel--resizing': isResizingTerminal }"
          :style="{ width: `${terminalWidth}px` }"
          aria-label="工作区终端抽屉"
        >
          <div
            class="terminal-panel__resize"
            role="separator"
            aria-orientation="vertical"
            aria-label="拖拽调整终端宽度，双击恢复默认"
            data-testid="terminal-resize-handle"
            @pointerdown="startTerminalResize"
            @dblclick="resetTerminalWidth"
          />
          <div class="panel-heading">
            <h2>工作区终端</h2>
            <button class="panel-heading__collapse" type="button" aria-label="关闭终端抽屉" @click="rightOpen = false">✕ 关闭</button>
          </div>
          <WorkspaceTerminal v-if="terminalMounted" :workspace-id="workspaceId" />
        </aside>
      </Transition>
    </section>
  </div>
  <section v-else class="session-empty" role="alert">
    <h1>找不到工作区会话</h1>
    <p>请从项目或工作区入口重新打开。</p>
    <RouterLink to="/projects">返回项目列表</RouterLink>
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

.resource-list {
  display: grid;
  gap: 0.45rem;
  margin: 0;
  padding: 0;
  list-style: none;
}

.resource-item {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding: 0.55rem 0.6rem;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-md);
  background: var(--color-surface-inset);
}

.resource-item__icon { font-size: 0.9rem; }

.resource-item__body {
  display: grid;
  min-width: 0;
  gap: 0.1rem;
}

.resource-item__body strong {
  color: var(--color-text-primary);
  font: 700 0.72rem ui-monospace, SFMono-Regular, Menlo, monospace;
}

.resource-item__body small {
  overflow: hidden;
  color: var(--color-text-muted);
  font-size: 0.62rem;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.resource-item__state {
  width: 0.45rem;
  height: 0.45rem;
  margin-left: auto;
  flex: 0 0 auto;
  border-radius: 50%;
  background: var(--color-accent);
}

.resource-link {
  width: fit-content;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--color-accent);
  cursor: pointer;
  font-size: 0.7rem;
  font-weight: 700;
  text-decoration: none;
}

.resource-link:hover { text-decoration: underline; }

.resource-hint {
  margin: auto 0 0;
  color: var(--color-text-muted);
  font-size: 0.64rem;
  line-height: 1.5;
}

.chat-column {
  display: flex;
  min-width: 0;
  flex: 1;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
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

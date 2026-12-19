<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { ElDrawer } from 'element-plus'
import WorkspaceEditorBody from './WorkspaceEditorBody.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

/**
 * 工作区编辑器抽屉：从右侧滑出，承载整个编辑器界面（文件树 + 编辑区 + 变更预览）。
 * 内容随抽屉关闭保留（不销毁组件），草稿由 coding store 继续持有；
 * 打开动画完成与全屏切换后都会触发 Monaco layout()。
 */
interface Props {
  workspaceId: string
  modelValue: boolean
}
const props = defineProps<Props>()
const emit = defineEmits<{ 'update:modelValue': [value: boolean]; openVersions: [] }>()

const RELAYOUT_FALLBACK_MS = 320
const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value),
})
const isFullscreen = ref(false)
const hasBeenOpened = ref(false)
const drawerSize = computed(() => '100%')

const bodyRef = ref<InstanceType<typeof WorkspaceEditorBody> | null>(null)
let fallbackTimer: number | undefined

function relayoutNow() {
  bodyRef.value?.relayout()
}

/**
 * 清除挂起的兜底重布局定时器。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function clearFallbackTimer() {
  if (fallbackTimer === undefined) return
  window.clearTimeout(fallbackTimer)
  fallbackTimer = undefined
}

/**
 * 触发编辑器重新布局：优先等抽屉宽度过渡结束（transitionend），
 * 定时器仅作为无过渡场景（首次打开、过渡被取消）的兜底。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function scheduleRelayout() {
  void nextTick().then(() => {
    clearFallbackTimer()
    fallbackTimer = window.setTimeout(relayoutNow, RELAYOUT_FALLBACK_MS)
  })
}

/**
 * 抽屉宽度过渡结束后立即重布局，并取消兜底定时器。
 * @param event 过渡事件
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function handleTransitionEnd(event: TransitionEvent) {
  if (event.propertyName !== 'width' || event.target !== event.currentTarget) return
  clearFallbackTimer()
  relayoutNow()
}

/**
 * 抽屉打开动画完成后重新布局 Monaco。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function handleOpened() {
  scheduleRelayout()
}

/**
 * 全屏/还原切换：尺寸变化过渡结束后重新布局 Monaco（兜底定时器覆盖无过渡场景）。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
function toggleFullscreen() {
  isFullscreen.value = !isFullscreen.value
  scheduleRelayout()
}

onBeforeUnmount(() => {
  clearFallbackTimer()
})

watch(visible, (open) => {
  if (!open) {
    clearFallbackTimer()
    return
  }
  // 首次打开后才挂载编辑器主体，之后关闭仅隐藏不销毁，保证草稿与标签不丢
  hasBeenOpened.value = true
  scheduleRelayout()
}, { immediate: true })
</script>

<template>
  <ElDrawer
    v-model="visible"
    data-testid="workspace-editor-drawer"
    :data-fullscreen="isFullscreen ? 'true' : 'false'"
    :title="t('cd.drawerTitle', { id: props.workspaceId })"
    :size="drawerSize"
    :teleported="false"
    :destroy-on-close="false"
    :modal="false"
    :show-close="false"
    class="workspace-editor-drawer"
    :class="{ 'workspace-editor-drawer--fullscreen': isFullscreen }"
    @opened="handleOpened"
    @transitionend="handleTransitionEnd"
  >
    <template #header>
      <div class="workspace-editor-drawer__heading">
        <strong>{{ t('cd.editorTitle') }}</strong>
        <span class="workspace-editor-drawer__path">{{ props.workspaceId }}</span>
        <button class="workspace-editor-drawer__fullscreen" data-testid="editor-fullscreen-toggle" type="button" @click="toggleFullscreen">
          {{ isFullscreen ? t('cd.restore') : t('cd.fullscreen') }}
        </button>
        <button class="workspace-editor-drawer__close" data-testid="editor-drawer-close" type="button" :aria-label="t('cd.closeDrawerAria')" @click="visible = false">✕</button>
      </div>
    </template>
    <div class="workspace-editor-drawer__body">
      <WorkspaceEditorBody
        v-if="hasBeenOpened"
        ref="bodyRef"
        :workspace-id="props.workspaceId"
        @open-versions="emit('openVersions')"
      />
    </div>
  </ElDrawer>
</template>

<style lang="scss" scoped>
/* 默认铺满左侧全局导航右侧、顶栏下方的主工作区；全屏时再覆盖整个视口 */
.workspace-editor-drawer {
  position: fixed;
  z-index: 60;
  top: 3.5rem !important;
  right: 0 !important;
  bottom: 0 !important;
  left: 4.8rem !important;
  width: calc(100vw - 4.8rem) !important;
  height: calc(100vh - 3.5rem) !important;
  background: var(--color-surface);
  transition: width 0.25s ease, left 0.25s ease, top 0.25s ease, height 0.25s ease;
}
.workspace-editor-drawer--fullscreen {
  top: 0 !important;
  left: 0 !important;
  width: 100vw !important;
  height: 100vh !important;
}
@media (max-width: 48rem) {
  .workspace-editor-drawer { top: 0 !important; left: 0 !important; width: 100vw !important; height: 100vh !important; }
}
.workspace-editor-drawer__heading { display: flex; align-items: center; min-width: 0; gap: 0.6rem; color: var(--color-text-primary); font-size: 0.85rem; }
.workspace-editor-drawer__path { overflow: hidden; color: var(--color-text-muted); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.68rem; text-overflow: ellipsis; white-space: nowrap; }
.workspace-editor-drawer__fullscreen { margin-left: auto; padding: 0.3rem 0.7rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-text-secondary); cursor: pointer; font-size: 0.7rem; font-weight: 800; }
.workspace-editor-drawer__fullscreen:hover { border-color: var(--color-accent); color: var(--color-accent); }
.workspace-editor-drawer__close { padding: 0.3rem 0.55rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.78rem; }
.workspace-editor-drawer__close:hover { background: var(--color-danger-soft); color: var(--color-danger); }
.workspace-editor-drawer__body { display: flex; min-height: 0; height: 100%; }
.workspace-editor-drawer__body > * { width: 100%; }
:deep(.el-drawer) { transition: width 0.3s ease; }
</style>

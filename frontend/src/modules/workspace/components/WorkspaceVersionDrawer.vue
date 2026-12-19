<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { ElDrawer } from 'element-plus'
import WorkspaceVersionTimeline from './WorkspaceVersionTimeline.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  workspaceId: string
  zIndex?: number
  overEditor?: boolean
}

const props = withDefaults(defineProps<Props>(), { zIndex: undefined, overEditor: false })
const emit = defineEmits<{ close: [] }>()

function onWindowKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') emit('close')
}

onMounted(() => window.addEventListener('keydown', onWindowKeydown))
onBeforeUnmount(() => window.removeEventListener('keydown', onWindowKeydown))
</script>

<template>
  <ElDrawer
    :model-value="true"
    :title="t('ws.versionManageTitle')"
    :size="props.overEditor ? '100%' : '48rem'"
    :z-index="props.zIndex"
    :with-header="false"
    :close-on-press-escape="false"
    :destroy-on-close="true"
    class="workspace-version-drawer"
    :class="{ 'version-drawer-over-editor': props.overEditor }"
    data-testid="workspace-version-drawer"
    :aria-label="t('ws.versionManageAria', { id: props.workspaceId })"
    @close="emit('close')"
  >
    <div class="version-drawer__header">
      <div>
        <p class="version-drawer__eyebrow">WORKSPACE / VERSION CONTROL</p>
        <h2 class="version-drawer__title">{{ t('ws.versionTitle') }}</h2>
      </div>
      <button class="app-drawer__close version-drawer__close" type="button" :aria-label="t('ws.closeDrawerAria')" data-testid="version-drawer-close" @click="emit('close')">✕</button>
    </div>
    <div class="version-drawer__body">
      <WorkspaceVersionTimeline :workspace-id="props.workspaceId" :embedded="true" />
    </div>
  </ElDrawer>
</template>

<style lang="scss">
.workspace-version-drawer { display: flex; flex-direction: column; }
.workspace-version-drawer .el-drawer__body { flex: 1; min-height: 0; overflow: auto; padding: 0; }
.workspace-version-drawer .version-drawer__header { display: flex; align-items: start; justify-content: space-between; gap: 0.75rem; padding: 1.1rem 1.1rem 0.85rem; border-bottom: 1px solid var(--color-border); background: var(--color-surface); }
.version-drawer__eyebrow { margin: 0 0 0.4rem; color: var(--color-accent); font-size: 0.62rem; font-weight: 800; letter-spacing: 0.1em; }
.version-drawer__title { margin: 0; color: var(--color-text-primary); font-size: 1rem; }
.version-drawer__close { padding: 0.25rem 0.5rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.9rem; }
.version-drawer__close:hover { background: var(--color-danger-soft); color: var(--color-danger); }
.version-drawer__body { padding: 1rem 1.1rem; }

/* 盖在编辑器区域正上方：与编辑器默认可视区域对齐（导航右侧、顶栏下方） */
.workspace-version-drawer.version-drawer-over-editor {
  position: fixed;
  top: 3.5rem !important;
  right: 0 !important;
  bottom: 0 !important;
  left: 4.8rem !important;
  width: calc(100vw - 4.8rem) !important;
  height: calc(100vh - 3.5rem) !important;
}
@media (max-width: 48rem) {
  .workspace-version-drawer.version-drawer-over-editor { top: 0 !important; left: 0 !important; width: 100vw !important; height: 100vh !important; }
}
</style>

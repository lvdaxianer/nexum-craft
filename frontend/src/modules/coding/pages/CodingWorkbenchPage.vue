<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import WorkbenchToolbar from '../components/WorkbenchToolbar.vue'
import WorkspaceEditorBody from '../components/WorkspaceEditorBody.vue'
import { useCodingStore } from '../stores/coding.store'
import { ElButton } from 'element-plus'
import { useI18n } from '@/i18n'

const { t } = useI18n()

const route = useRoute()
const codingStore = useCodingStore()
const workspaceId = computed(() => String(route.params.id))

/**
 * 保存编辑器当前文件。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function saveFile() {
  void codingStore.saveFile()
}

/**
 * 重试加载当前工作区编辑器。
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
function retryWorkspaceLoad() {
  void codingStore.loadWorkspace(workspaceId.value)
}
</script>

<template>
  <div v-if="workspaceId" class="coding-workbench">
    <section class="workbench-heading">
      <div>
        <p class="workbench-heading__eyebrow">WORKSPACE EDITOR / NEXUM SESSION</p>
        <h1>{{ t('cd.pageTitle') }}</h1>
        <p>{{ t('cd.pageDesc') }}</p>
      </div>
      <span class="workbench-heading__hint">{{ t('cd.pageHint') }}</span>
    </section>

    <WorkbenchToolbar :workspace-id="workspaceId" @save="saveFile" />
    <p v-if="codingStore.isLoading" class="workbench-feedback" role="status">{{ t('cd.syncingFiles') }}</p>
    <p v-if="codingStore.loadError" class="workbench-feedback workbench-feedback--error" role="alert">{{ codingStore.loadError }} <ElButton link type="primary" @click="retryWorkspaceLoad">{{ t('common.retry') }}</ElButton></p>

    <div class="workbench-body">
      <WorkspaceEditorBody :workspace-id="workspaceId" />
    </div>
  </div>
</template>

<style lang="scss" scoped>
.coding-workbench { display: grid; min-width: 0; min-height: calc(100vh - 7.5rem); gap: 1rem; }
.workbench-heading { display: flex; align-items: end; justify-content: space-between; gap: 1rem; }
.workbench-heading__eyebrow { margin: 0 0 0.6rem; color: var(--color-accent); font-size: 0.67rem; font-weight: 800; letter-spacing: 0.12em; }
.workbench-heading h1 { margin: 0; color: var(--color-text-primary); font-size: clamp(1.8rem, 4vw, 2.7rem); letter-spacing: -0.07em; }
.workbench-heading p:last-child { margin: 0.6rem 0 0; color: var(--color-text-secondary); font-size: 0.78rem; line-height: 1.6; }
.workbench-heading__hint { color: var(--color-text-muted); font-size: 0.68rem; }
.workbench-feedback { margin: 0; padding: 0.6rem 0.8rem; border: 1px solid var(--color-accent-soft-strong); border-radius: var(--radius-sm); background: var(--color-accent-soft); color: var(--color-accent); font-size: 0.72rem; }
.workbench-feedback--error { border-color: var(--color-danger-line); background: var(--color-danger-soft); color: var(--color-danger); }
.workbench-feedback .el-button { margin-left: 0.45rem; border: 0; background: transparent; color: inherit; cursor: pointer; font-weight: 800; text-decoration: underline; }
.workbench-body { display: flex; min-height: 0; flex: 1; }
.workbench-body > * { width: 100%; }
@media (max-width: 40rem) { .workbench-heading { align-items: stretch; flex-direction: column; } .workbench-heading__hint { align-self: flex-start; } }
</style>

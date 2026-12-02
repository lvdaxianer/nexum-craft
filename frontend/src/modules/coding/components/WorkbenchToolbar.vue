<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { ElButton, ElTag } from 'element-plus'
import { useWorkspaceStore } from '@/modules/workspace/stores/workspace.store'
import { useCodingStore } from '../stores/coding.store'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const emit = defineEmits<{ save: []; run: [] }>()
const workspaceStore = useWorkspaceStore()
const codingStore = useCodingStore()
const { activeFile } = storeToRefs(codingStore)
const workspace = computed(() => workspaceStore.getWorkspaceById(props.workspaceId))
const saveLabel = computed(() => {
  if (activeFile.value?.saveStatus === 'saving') return '保存中…'
  if (activeFile.value?.saveStatus === 'failed') return '重试保存'
  if (activeFile.value?.saveStatus === 'unsaved') return '保存'
  return '已保存'
})
</script>

<template>
  <header class="workbench-toolbar">
    <div class="workbench-toolbar__context">
      <RouterLink to="/workspaces" aria-label="返回工作区列表">← 工作区</RouterLink>
      <span class="workbench-toolbar__divider">/</span>
      <strong>{{ workspace?.name || '未知工作区' }}</strong>
      <span class="workbench-toolbar__branch">{{ workspace?.branch || '无分支' }}</span>
    </div>
    <div class="workbench-toolbar__actions">
      <ElTag class="save-state" :type="activeFile?.saveStatus === 'failed' ? 'danger' : activeFile?.saveStatus === 'unsaved' ? 'warning' : 'success'" effect="plain">{{ saveLabel }}</ElTag>
      <ElButton class="toolbar-button" :disabled="!activeFile || activeFile.saveStatus === 'saved' || activeFile.saveStatus === 'saving'" :loading="activeFile?.saveStatus === 'saving'" @click="emit('save')">{{ saveLabel }}</ElButton>
      <ElButton class="toolbar-button toolbar-button--primary" type="primary" @click="emit('run')">运行检查</ElButton>
    </div>
  </header>
</template>

<style lang="scss" scoped>
.workbench-toolbar { display: flex; align-items: center; justify-content: space-between; gap: 1rem; min-width: 0; padding: 0.8rem 1rem; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.workbench-toolbar__context, .workbench-toolbar__actions { display: flex; align-items: center; min-width: 0; gap: 0.6rem; }
.workbench-toolbar__context { overflow: hidden; color: var(--color-text-secondary); font-size: 0.75rem; }
.workbench-toolbar__context a { color: var(--color-text-muted); text-decoration: none; }
.workbench-toolbar__context a:hover { color: var(--color-accent); }
.workbench-toolbar__context strong { overflow: hidden; color: var(--color-text-primary); text-overflow: ellipsis; white-space: nowrap; }
.workbench-toolbar__divider { color: var(--color-text-muted); }
.workbench-toolbar__branch { overflow: hidden; max-width: 15rem; padding: 0.25rem 0.45rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.65rem; text-overflow: ellipsis; white-space: nowrap; }
.workbench-toolbar__actions :deep(.el-button) { min-height: 2rem; border-radius: var(--radius-sm); font-size: 0.7rem; }
.workbench-toolbar__actions :deep(.el-button:not(.el-button--primary)) { border-color: var(--color-border-strong); background: transparent; color: var(--color-text-secondary); }
.workbench-toolbar__actions :deep(.el-button--primary) { border-color: var(--color-accent); background: var(--color-accent); color: var(--color-on-accent); }
.save-state { border-color: transparent; font-size: 0.65rem; }
@media (max-width: 56rem) { .workbench-toolbar__branch, .workbench-toolbar__divider { display: none; } }
@media (max-width: 40rem) { .workbench-toolbar { align-items: stretch; flex-direction: column; } .workbench-toolbar__actions { justify-content: flex-end; } .workbench-toolbar__actions :deep(.el-tag) { margin-right: auto; } }
</style>

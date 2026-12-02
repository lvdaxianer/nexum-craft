<script setup lang="ts">
import { computed } from 'vue'
import { storeToRefs } from 'pinia'
import { useCodingStore } from '../stores/coding.store'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()
const { activeFileId, fileState } = storeToRefs(store)
const folders = computed(() => fileState.value.filter((file) => file.kind === 'folder'))
const files = computed(() => fileState.value.filter((file) => file.kind === 'file'))
</script>

<template>
  <section class="file-tree panel-surface" aria-labelledby="file-tree-title">
    <div class="panel-heading">
      <div><span class="panel-kicker">WORKSPACE FILES</span><h2 id="file-tree-title">文件树</h2></div>
      <span class="file-count">{{ files.length }} files</span>
    </div>
    <div class="tree-root" role="tree" :aria-label="`${props.workspaceId} 文件树`">
      <div v-for="folder in folders" :key="folder.id" class="tree-folder" role="treeitem" aria-expanded="true">
        <span class="tree-icon" aria-hidden="true">⌄</span><span>{{ folder.name }}</span>
      </div>
      <button v-for="file in files" :key="file.id" class="tree-file" :class="{ 'is-active': activeFileId === file.id }" :data-file-id="file.id" type="button" role="treeitem" :aria-selected="activeFileId === file.id" @click="store.selectFile(file.id)">
        <span class="tree-icon" aria-hidden="true">{{ file.language === 'vue' ? '◇' : file.language === 'typescript' ? 'TS' : '·' }}</span>
        <span class="tree-file__name">{{ file.name }}</span>
        <span v-if="file.saveStatus === 'unsaved'" class="tree-file__dirty" aria-label="未保存">•</span>
      </button>
    </div>
    <div class="tree-footer"><span>物理路径受限</span><span aria-hidden="true">⌁</span></div>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.file-tree { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.5rem; padding: 1rem; border-bottom: 1px solid var(--color-border); }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.12em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.95rem; }
.file-count { color: var(--color-text-muted); font-size: 0.65rem; }
.tree-root { min-height: 0; padding: 0.6rem; overflow: auto; }
.tree-folder, .tree-file { display: flex; align-items: center; width: 100%; gap: 0.5rem; padding: 0.55rem 0.55rem; border: 0; border-radius: var(--radius-sm); color: var(--color-text-secondary); font-size: 0.75rem; text-align: left; }
.tree-folder { color: var(--color-text-muted); font-weight: 800; }
.tree-file { padding-left: 1.35rem; background: transparent; cursor: pointer; }
.tree-file:hover, .tree-file.is-active { background: var(--color-accent-soft); color: var(--color-text-primary); }
.tree-icon { width: 1rem; color: var(--color-accent); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.65rem; text-align: center; }
.tree-file__name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tree-file__dirty { margin-left: auto; color: var(--color-warning); }
.tree-footer { display: flex; justify-content: space-between; margin-top: auto; padding: 0.8rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.65rem; }
</style>

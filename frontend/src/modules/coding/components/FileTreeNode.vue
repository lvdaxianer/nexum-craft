<script setup lang="ts">
import type { FileTreeNode } from '../stores/coding.store'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props {
  node: FileTreeNode
  depth: number
  activeFileId: string
}
const props = defineProps<Props>()
const emit = defineEmits<{
  select: [id: string]
  remove: [node: FileTreeNode]
  folderContextmenu: [payload: { node: FileTreeNode; x: number; y: number }]
}>()

function handleFolderContextmenu(event: MouseEvent) {
  emit('folderContextmenu', { node: props.node, x: event.clientX, y: event.clientY })
}
</script>

<template>
  <li :data-depth="props.depth" :class="props.node.kind === 'folder' ? 'tree-dir' : 'tree-leaf'" role="treeitem" :aria-expanded="props.node.kind === 'folder' ? 'true' : undefined" :aria-selected="props.node.kind === 'file' ? props.activeFileId === props.node.id : undefined">
    <div v-if="props.node.kind === 'folder'" class="tree-row is-folder" :data-dir-path="props.node.path" :data-depth="props.depth" @contextmenu.prevent.stop="handleFolderContextmenu">
      <span class="tree-row__icon" aria-hidden="true">⌄</span>
      <span class="tree-row__name">{{ props.node.name }}</span>
      <button class="tree-row__delete" :data-delete="`folder:${props.node.id}`" type="button" :aria-label="t('cd.deleteFolderAria', { path: props.node.path })" @click="emit('remove', props.node)">×</button>
    </div>
    <div v-else class="tree-row is-file" :class="{ 'is-active': props.activeFileId === props.node.id }" :data-file-id="props.node.id" :data-file-path="props.node.path" :data-depth="props.depth" :title="props.node.path" role="button" tabindex="0" @click="emit('select', props.node.id)" @keydown.enter="emit('select', props.node.id)">
      <span class="tree-row__icon" aria-hidden="true">{{ props.node.language === 'vue' ? '◇' : props.node.language === 'typescript' ? 'TS' : props.node.binary ? 'B' : '·' }}</span>
      <span class="tree-row__name">{{ props.node.name }}</span>
      <span v-if="props.node.binary" class="tree-row__badge">{{ t('cd.binaryBadge') }}</span>
      <span v-else-if="props.node.saveStatus === 'unsaved'" :class="'tree-row__dirty'" :aria-label="t('cd.unsavedAria')">•</span>
      <button class="tree-row__delete" :data-delete="`file:${props.node.id}`" type="button" :aria-label="t('cd.deleteFileAria', { path: props.node.path })" @click.stop="emit('remove', props.node)">×</button>
    </div>
    <ul v-if="props.node.children.length" class="tree-children" role="group">
      <FileTreeNode v-for="child in props.node.children" :key="child.id" :node="child" :depth="props.depth + 1" :active-file-id="props.activeFileId" @select="emit('select', $event)" @remove="emit('remove', $event)" @folder-contextmenu="emit('folderContextmenu', $event)" />
    </ul>
  </li>
</template>

<style lang="scss" scoped>
.tree-dir, .tree-leaf { display: block; min-width: 0; list-style: none; }
.tree-children { display: grid; gap: 0.1rem; margin: 0; padding: 0 0 0 0.9rem; }
.tree-row { display: flex; align-items: center; width: 100%; gap: 0.45rem; padding: 0.4rem 0.5rem; border: 0; border-radius: var(--radius-sm); color: var(--color-text-secondary); font-size: 0.74rem; text-align: left; }
.tree-row.is-folder { color: var(--color-text-muted); font-weight: 800; }
.tree-row.is-file { background: transparent; cursor: pointer; }
.tree-row.is-file:hover, .tree-row.is-file.is-active { background: var(--color-accent-soft); color: var(--color-text-primary); }
.tree-row__icon { width: 1rem; flex: 0 0 auto; color: var(--color-accent); font-family: ui-monospace, SFMono-Regular, monospace; font-size: 0.62rem; text-align: center; }
.tree-row__name { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tree-row__badge { margin-left: auto; padding: 0.08rem 0.35rem; border-radius: var(--radius-pill); background: var(--color-fill); color: var(--color-text-muted); font-size: 0.58rem; }
.tree-row__dirty { margin-left: auto; color: var(--color-warning); }
.tree-row__delete { margin-left: auto; padding: 0 0.3rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.8rem; opacity: 0; }
.tree-row:hover .tree-row__delete, .tree-row__delete:focus-visible { opacity: 1; }
.tree-row__delete:hover { background: var(--color-danger-soft); color: var(--color-danger); }
.tree-row__badge + .tree-row__delete, .tree-row__dirty + .tree-row__delete { margin-left: 0.2rem; }
</style>

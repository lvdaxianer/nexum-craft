<script setup lang="ts">
import { computed, inject } from 'vue'
import { useI18n } from '@/i18n'
import {
  FILE_TREE_EXPANDED_SET_KEY,
  FILE_TREE_VIEW_MAP_KEY,
} from '../utils/file-tree-view'

defineOptions({ name: 'FileTreeNode' })

interface Props {
  nodePath: string
  depth: number
  activeFileId: string
}

const props = defineProps<Props>()
const emit = defineEmits<{
  toggle: [path: string]
  select: [id: string]
  remove: [nodePath: string]
  folderContextmenu: [payload: { path: string; x: number; y: number }]
}>()

const MAX_INDENT_DEPTH = 5
const INDENT_STEP_PX = 12
const BASE_PADDING_PX = 8
const ICON_EXPANDED = '⌄'
const ICON_COLLAPSED = '›'
const TREE_ICONS = {
  vue: '◇',
  typescript: 'TS',
  binary: 'B',
  plain: '·',
} as const

const { t } = useI18n()
const viewMap = inject(FILE_TREE_VIEW_MAP_KEY)
const expandedSet = inject(FILE_TREE_EXPANDED_SET_KEY)

const node = computed(() => viewMap?.value.get(props.nodePath))
const isFolder = computed(() => node.value?.kind === 'folder')
const isExpanded = computed(() => {
  const current = node.value
  // 非目录节点不存在展开态。
  if (!current || current.kind !== 'folder') return false
  return expandedSet?.value.has(current.path) ?? false
})
const childPaths = computed(() => node.value?.children.map((child) => child.path) ?? [])
const rowPaddingLeft = computed(() => {
  const cappedDepth = Math.min(props.depth, MAX_INDENT_DEPTH)
  return `${cappedDepth * INDENT_STEP_PX + BASE_PADDING_PX}px`
})
const LANGUAGE_ICONS: Record<string, string> = {
  vue: TREE_ICONS.vue,
  typescript: TREE_ICONS.typescript,
}
const iconText = computed(() => {
  const current = node.value
  // 映射尚未就绪时显示通用占位图标。
  if (!current) return TREE_ICONS.plain
  // 目录行使用展开/收起箭头图标。
  if (current.kind === 'folder') return isExpanded.value ? ICON_EXPANDED : ICON_COLLAPSED
  // 二进制文件统一使用 B 标识替代文字徽标。
  if (current.binary) return TREE_ICONS.binary
  // 已知语言映射对应缩写图标，其余使用普通圆点。
  return LANGUAGE_ICONS[current.language ?? ''] ?? TREE_ICONS.plain
})
const fileTitle = computed(() => {
  const current = node.value
  // 节点未就绪时返回空提示。
  if (!current) return ''
  // 普通文本文件悬停提示仅展示完整路径。
  if (!current.binary) return current.path
  return t('cd.binaryPathTitle', { path: current.path, badge: t('cd.binaryBadge') })
})

/**
 * 文件夹行右键上下文事件转发给外层（携带真实目录路径）。
 *
 * @param event 鼠标事件
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleFolderContextmenu(event: MouseEvent): void {
  const current = node.value
  // 只有已解析的真实目录节点才派发右键上下文事件。
  if (!current) return
  emit('folderContextmenu', { path: current.path, x: event.clientX, y: event.clientY })
}

/**
 * 键盘 Enter 触发文件选择。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function handleFileKeydown(): void {
  if (node.value) emit('select', node.value.id)
}
</script>

<template>
  <li
    v-if="node"
    :class="isFolder ? 'tree-dir' : 'tree-leaf'"
    role="treeitem"
    :aria-expanded="isFolder ? isExpanded : undefined"
    :aria-selected="!isFolder ? props.activeFileId === node.id : undefined"
  >
    <div
      v-if="isFolder"
      class="tree-row is-folder"
      role="button"
      tabindex="0"
      :data-dir-path="node.path"
      :data-depth="props.depth"
      :aria-expanded="isExpanded"
      :style="{ paddingLeft: rowPaddingLeft }"
      :title="node.path"
      @click="emit('toggle', node.path)"
      @keydown.enter.prevent="emit('toggle', node.path)"
      @keydown.space.prevent="emit('toggle', node.path)"
      @contextmenu.prevent.stop="handleFolderContextmenu"
    >
      <span class="tree-row__icon" aria-hidden="true">{{ iconText }}</span>
      <span class="tree-row__name">{{ node.displayName }}</span>
      <button
        class="tree-row__delete"
        :data-delete="`folder:${node.id}`"
        type="button"
        :aria-label="t('cd.deleteFolderAria', { path: node.path })"
        @click.stop="emit('remove', node.path)"
      >×</button>
    </div>
    <div
      v-else
      class="tree-row is-file"
      role="button"
      tabindex="0"
      :class="{ 'is-active': props.activeFileId === node.id }"
      :data-file-id="node.id"
      :data-file-path="node.path"
      :data-depth="props.depth"
      :style="{ paddingLeft: rowPaddingLeft }"
      :title="fileTitle"
      :aria-label="fileTitle"
      @click="emit('select', node.id)"
      @keydown.enter="handleFileKeydown"
    >
      <span class="tree-row__icon" aria-hidden="true">{{ iconText }}</span>
      <span class="tree-row__name">{{ node.displayName }}</span>
      <span v-if="node.saveStatus === 'unsaved' && !node.binary" class="tree-row__dirty" :aria-label="t('cd.unsavedAria')">•</span>
      <button
        class="tree-row__delete"
        :data-delete="`file:${node.id}`"
        type="button"
        :aria-label="t('cd.deleteFileAria', { path: node.path })"
        @click.stop="emit('remove', node.path)"
      >×</button>
    </div>
    <ul v-if="isFolder && isExpanded && childPaths.length" class="tree-children" role="group">
      <FileTreeNode
        v-for="childPath in childPaths"
        :key="childPath"
        :node-path="childPath"
        :depth="props.depth + 1"
        :active-file-id="props.activeFileId"
        @toggle="emit('toggle', $event)"
        @select="emit('select', $event)"
        @remove="emit('remove', $event)"
        @folder-contextmenu="emit('folderContextmenu', $event)"
      />
    </ul>
  </li>
</template>

<style lang="scss" scoped>
.tree-dir, .tree-leaf { display: block; min-width: 0; list-style: none; }
.tree-children { display: grid; gap: 0.1rem; margin: 0; padding: 0; }
.tree-row {
  display: flex;
  align-items: center;
  width: 100%;
  min-height: 1.95rem;
  gap: 0.4rem;
  padding-top: 0.3rem;
  padding-right: 0.4rem;
  padding-bottom: 0.3rem;
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  font-size: 0.74rem;
  line-height: 1.3;
  text-align: left;
  cursor: pointer;
  user-select: none;
}
.tree-row.is-folder { color: var(--color-text-muted); font-weight: 700; background: transparent; }
.tree-row.is-file { background: transparent; }
.tree-row.is-folder:hover,
.tree-row.is-file:hover,
.tree-row.is-file.is-active { background: var(--color-accent-soft); color: var(--color-text-primary); }
.tree-row__icon { width: 1rem; flex: 0 0 1rem; color: var(--color-accent); font-family: var(--font-mono); font-size: 0.64rem; text-align: center; }
.tree-row__name { flex: 1 1 auto; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.tree-row__dirty { flex: 0 0 auto; color: var(--color-warning); font-size: 0.8rem; }
.tree-row__delete {
  width: 1.3rem;
  flex: 0 0 1.3rem;
  margin-left: 0;
  padding: 0;
  border: 0;
  border-radius: var(--radius-sm);
  background: transparent;
  color: var(--color-text-muted);
  font-size: 0.85rem;
  line-height: 1.3;
  opacity: 0;
  cursor: pointer;
}
.tree-row:hover .tree-row__delete,
.tree-row:focus-within .tree-row__delete,
.tree-row__delete:focus-visible { opacity: 1; }
.tree-row__delete:hover { background: var(--color-danger-soft); color: var(--color-danger); }
</style>

<script setup lang="ts">
import { computed, provide, shallowRef, watch } from 'vue'
import { ElButton, ElMessage, ElMessageBox } from 'element-plus'
import { storeToRefs } from 'pinia'
import { useCodingStore, type FileTreeNode as TreeNode } from '../stores/coding.store'
import FileTreeNode from './FileTreeNode.vue'
import { useI18n } from '@/i18n'
import {
  FILE_TREE_EXPANDED_SET_KEY,
  FILE_TREE_EXPANDED_STORAGE_PREFIX,
  FILE_TREE_VIEW_MAP_KEY,
  buildCompactFileTree,
  collectFolderPaths,
  filterFileTreeView,
  findAncestorFolderPaths,
  type FileTreeViewNode,
} from '../utils/file-tree-view'
import { readStoredExpanded, writeStoredExpanded } from '../utils/file-tree-storage'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const emit = defineEmits<{ upload: [] }>()
const store = useCodingStore()
const { activeFileId, fileTree } = storeToRefs(store)
const { t } = useI18n()

const fileCount = computed(() => countFiles(fileTree.value))
const searchQuery = shallowRef('')
const creatingFile = shallowRef(false)
const viewTree = computed(() => buildCompactFileTree(fileTree.value))
const filteredViewTree = computed(() => filterFileTreeView(viewTree.value, searchQuery.value))
const displayedTree = computed(() => (searchQuery.value.trim() ? filteredViewTree.value : viewTree.value))
const storedExpanded = shallowRef<string[]>(readStoredExpanded(props.workspaceId))
const searchCollapsed = shallowRef<Set<string>>(new Set())
const folderMenu = shallowRef<{ path: string; x: number; y: number } | null>(null)

const visibleExpandedPaths = computed<Set<string>>(() => {
  if (!searchQuery.value.trim()) return new Set(storedExpanded.value)
  const visible = new Set(collectFolderPaths(displayedTree.value))
  searchCollapsed.value.forEach((path) => visible.delete(path))
  return visible
})
const viewNodeMap = computed<Map<string, FileTreeViewNode>>(() => {
  const map = new Map<string, FileTreeViewNode>()
  indexViewNodes(displayedTree.value, map)
  return map
})

provide(FILE_TREE_VIEW_MAP_KEY, viewNodeMap)
provide(FILE_TREE_EXPANDED_SET_KEY, visibleExpandedPaths)

watch(searchQuery, () => { searchCollapsed.value = new Set() })
watch(activeFileId, () => { ensureActiveFileVisible() }, { immediate: true })
watch(() => props.workspaceId, (workspaceId) => {
  storedExpanded.value = readStoredExpanded(workspaceId)
  searchCollapsed.value = new Set()
})

/**
 * 切换目录展开/收起；搜索期间只修改临时折叠集，不污染用户原记忆。
 *
 * @param path 被点击的真实目录路径
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function toggleFolder(path: string): void {
  if (searchQuery.value.trim()) {
    // 搜索期间仅记录临时折叠覆盖，避免覆盖用户持久化的展开偏好。
    searchCollapsed.value = toggledSet(searchCollapsed.value, path)
    return
  }
  // 非搜索态下把切换后的集合写回本机记忆。
  const next = toggledSet(new Set(storedExpanded.value), path)
  storedExpanded.value = writeStoredExpanded(props.workspaceId, Array.from(next))
}

/**
 * 全部收起并清空当前工作区的展开记忆。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function collapseAllFolders(): void {
  searchCollapsed.value = new Set()
  storedExpanded.value = writeStoredExpanded(props.workspaceId, [])
}

/**
 * 确保当前活动文件的祖先目录处于展开状态以便在树中定位。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function ensureActiveFileVisible(): void {
  const filePath = store.activeFile?.path
  if (!filePath) return
  const ancestors = findAncestorFolderPaths(filePath)
  const current = new Set(storedExpanded.value)
  const missing = ancestors.filter((path) => !current.has(path))
  if (missing.length) {
    // 只有存在未展开祖先时才写入新数组与存储，避免无意义重渲染。
    storedExpanded.value = writeStoredExpanded(props.workspaceId, [...storedExpanded.value, ...missing])
  }
}

/**
 * 按路径查找视图节点并发起删除确认流程。
 *
 * @param path 要删除节点的真实路径
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function removeByPath(path: string): void {
  const node = viewNodeMap.value.get(path)
  // 视图索引中仍存在该路径时才发起删除确认。
  if (node) void requestDelete(node)
}

/**
 * 打开目录右键菜单（仅保存真实路径与坐标）。
 *
 * @param payload 目录路径与鼠标坐标
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function openFolderMenuByPath(payload: { path: string; x: number; y: number }): void {
  folderMenu.value = payload
}

/**
 * 返回切换某路径后的新 Set 实例（不可变更新）。
 *
 * @param source 原集合
 * @param path 要切换的路径
 * @returns 切换后的新集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function toggledSet(source: Set<string>, path: string): Set<string> {
  const next = new Set(source)
  if (next.has(path)) {
    // 已展开路径再次点击时收起。
    next.delete(path)
  } else {
    // 收起状态路径再次点击时加入展开集合。
    next.add(path)
  }
  return next
}

/**
 * 将展示树索引为路径 -> 节点映射供递归子组件按路径查询。
 *
 * @param nodes 展示树节点列表
 * @param map 目标映射
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function indexViewNodes(nodes: FileTreeViewNode[], map: Map<string, FileTreeViewNode>): void {
  for (const node of nodes) {
    map.set(node.path, node)
    indexViewNodes(node.children, map)
  }
}

/**
 * 递归统计文件总数。
 *
 * @param nodes 文件树节点
 * @returns 文件数量
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function countFiles(nodes: TreeNode[]): number {
  return nodes.reduce((total, node) => total + (node.kind === 'file' ? 1 : countFiles(node.children)), 0)
}

/**
 * 在右键目录下新建文件（前缀使用该目录的真实完整路径）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createInMenuFolder() {
  const dirPath = folderMenu.value?.path ?? ''
  folderMenu.value = null
  void requestCreateFile(dirPath)
}

/**
 * 弹出输入框创建新文件并进入编辑标签。
 *
 * @param dirPath 目标目录路径（可空表示根目录）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function requestCreateFile(dirPath = '') {
  if (creatingFile.value) return
  folderMenu.value = null
  const prefix = dirPath ? `${dirPath}/` : ''
  let input = ''
  try {
    const result = await ElMessageBox.prompt(t('cd.createPromptDesc'), t('cd.createFile'), {
      confirmButtonText: t('cd.create'),
      cancelButtonText: t('common.cancel'),
      inputValue: prefix,
      inputPlaceholder: prefix ? `${prefix}example.md` : 'docs/example.md',
      inputValidator: (value) => {
        const name = String(value || '').trim()
        return (Boolean(name) && name !== prefix) || t('cd.nameRequired')
      },
    })
    input = String(result.value || '')
  } catch {
    return
  }
  creatingFile.value = true
  try {
    await store.createFile(input)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('cd.createFailed'))
  } finally {
    creatingFile.value = false
  }
}

/**
 * 删除前弹出 Element Plus 确认框；确认后调用删除 API 并移除节点，取消则不改动。
 *
 * @param node 目标文件或目录标识与路径（视图节点同样满足）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
async function requestDelete(node: Pick<TreeNode, 'id' | 'path' | 'kind'>) {
  try {
    await ElMessageBox.confirm(t('cd.deleteConfirm', { kind: node.kind === 'folder' ? t('cd.deleteFolder') : t('cd.deleteFile'), path: node.path }), t('cd.deleteConfirmTitle'), {
      confirmButtonText: t('common.delete'),
      cancelButtonText: t('common.cancel'),
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await store.deleteNode(node)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : t('cd.deleteFailed'))
  }
}
</script>

<template>
  <section class="file-tree panel-surface" aria-labelledby="file-tree-title">
    <div class="panel-heading">
      <div><span class="panel-kicker">WORKSPACE FILES</span><h2 id="file-tree-title">{{ t('cd.fileTreeTitle') }}</h2></div>
      <div class="panel-heading__meta">
        <span class="file-count">{{ t('cd.fileCount', { count: fileCount }) }}</span>
        <ElButton link size="small" type="primary" data-testid="collapse-all-folders" @click="collapseAllFolders">{{ t('cd.collapseAllFolders') }}</ElButton>
      </div>
    </div>
    <div class="tree-actions">
      <button type="button" class="tree-create-btn" data-testid="create-file" :disabled="creatingFile" @click="requestCreateFile()">{{ t('cd.newFile') }}</button>
      <button type="button" class="tree-create-btn" data-testid="tree-upload-entry" :title="t('cd.uploadTitle')" @click="emit('upload')">{{ t('cd.uploadEntry') }}</button>
    </div>
    <div class="tree-search">
      <input v-model="searchQuery" type="text" :placeholder="t('cd.searchPlaceholder')" :aria-label="t('cd.searchAria')" data-testid="file-search-input" />
      <button v-if="searchQuery" type="button" :aria-label="t('cd.clearSearchAria')" @click="searchQuery = ''">×</button>
    </div>
    <p v-if="searchQuery.trim() && !filteredViewTree.length" class="tree-empty-hint">{{ t('cd.noMatch', { query: searchQuery.trim() }) }}</p>
    <ul class="tree-root" role="tree" :aria-label="t('cd.fileTreeAria', { id: props.workspaceId })">
      <FileTreeNode
        v-for="node in displayedTree"
        :key="node.path"
        :node-path="node.path"
        :depth="0"
        :active-file-id="activeFileId"
        @toggle="toggleFolder"
        @select="store.selectFile"
        @remove="removeByPath"
        @folder-contextmenu="openFolderMenuByPath"
      />
    </ul>
    <div class="tree-footer"><span>{{ t('cd.pathRestricted') }}</span><span aria-hidden="true">⌁</span></div>
    <Teleport to="body">
      <template v-if="folderMenu">
        <div class="folder-menu-backdrop" data-testid="folder-menu-backdrop" @click="folderMenu = null" @contextmenu.prevent="folderMenu = null"></div>
        <div class="folder-context-menu" :style="{ left: `${folderMenu.x}px`, top: `${folderMenu.y}px` }" role="menu" data-testid="folder-context-menu">
          <div class="folder-context-menu__path">{{ folderMenu.path }}/</div>
          <button type="button" role="menuitem" data-testid="folder-menu-create" @click="createInMenuFolder">{{ t('cd.newFile') }}</button>
        </div>
      </template>
    </Teleport>
  </section>
</template>

<style lang="scss" scoped>
.panel-surface { min-width: 0; border: 1px solid var(--color-border); border-radius: var(--radius-lg); background: var(--color-surface); }
.file-tree { display: flex; min-height: 0; flex-direction: column; overflow: hidden; }
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.4rem; padding: 0.9rem 0.8rem; border-bottom: 1px solid var(--color-border); }
.panel-heading__meta { display: flex; flex-direction: column; align-items: flex-end; gap: 0.1rem; min-width: 0; }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.12em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.95rem; }
.tree-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 0.4rem; padding: 0.55rem 0.6rem 0; }
.tree-actions .tree-create-btn { padding: 0.32rem 0.4rem; }
.file-count { color: var(--color-text-muted); font-size: 0.64rem; white-space: nowrap; }
.tree-create-btn { padding: 0.25rem 0.4rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-accent); cursor: pointer; font-size: 0.68rem; font-weight: 700; white-space: nowrap; }
.tree-create-btn:hover { border-color: var(--color-accent); background: var(--color-accent-soft); }
.folder-menu-backdrop { position: fixed; inset: 0; z-index: 120; }
.folder-context-menu { position: fixed; z-index: 121; min-width: 10rem; padding: 0.3rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-md); background: var(--color-surface); box-shadow: 0 8px 24px rgb(0 0 0 / 14%); }
.folder-context-menu__path { padding: 0.2rem 0.5rem 0.35rem; color: var(--color-text-muted); font-size: 0.65rem; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.folder-context-menu button { display: block; width: 100%; padding: 0.4rem 0.5rem; border: 0; border-radius: var(--radius-sm); background: transparent; color: var(--color-text-primary); cursor: pointer; font-size: 0.75rem; text-align: left; }
.folder-context-menu button:hover { background: var(--color-accent-soft); color: var(--color-accent); }
.tree-search { display: flex; align-items: center; gap: 0.25rem; margin: 0.6rem 0.6rem 0; padding: 0 0.45rem; border: 1px solid var(--color-border); border-radius: var(--radius-sm); background: var(--color-surface-inset); }
.tree-search input { width: 100%; min-width: 0; padding: 0.38rem 0; border: 0; background: transparent; color: var(--color-text-primary); font-size: 0.72rem; outline: none; }
.tree-search button { padding: 0 0.2rem; border: 0; background: transparent; color: var(--color-text-muted); cursor: pointer; font-size: 0.9rem; }
.tree-empty-hint { margin: 0.5rem 0.75rem 0; color: var(--color-text-muted); font-size: 0.7rem; }
.tree-root { display: grid; align-content: start; gap: 0.1rem; min-height: 0; margin: 0; padding: 0.5rem 0.35rem; overflow: auto; }
.tree-footer { display: flex; justify-content: space-between; margin-top: auto; padding: 0.8rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.65rem; }
</style>

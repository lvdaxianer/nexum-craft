<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { storeToRefs } from 'pinia'
import { useCodingStore, type FileTreeNode as TreeNode } from '../stores/coding.store'
import FileTreeNode from './FileTreeNode.vue'
import { useI18n } from '@/i18n'

const { t } = useI18n()

interface Props { workspaceId: string }
const props = defineProps<Props>()
const emit = defineEmits<{ upload: [] }>()
const store = useCodingStore()
const { activeFileId, fileTree } = storeToRefs(store)
const fileCount = computed(() => countFiles(fileTree.value))
const searchQuery = ref('')
const filteredFileTree = computed(() => filterNodes(fileTree.value, searchQuery.value.trim().toLowerCase()))
const creatingFile = ref(false)

function filterNodes(nodes: TreeNode[], keyword: string): TreeNode[] {
  if (!keyword) return nodes
  return nodes.flatMap((node) => {
    const selfMatches = node.name.toLowerCase().includes(keyword) || node.path.toLowerCase().includes(keyword)
    if (node.kind === 'file') return selfMatches ? [node] : []
    if (selfMatches) return [node]
    const children = filterNodes(node.children, keyword)
    return children.length ? [{ ...node, children }] : []
  })
}
const folderMenu = ref<{ path: string; x: number; y: number } | null>(null)

function openFolderMenu(payload: { node: TreeNode; x: number; y: number }) {
  folderMenu.value = { path: payload.node.path, x: payload.x, y: payload.y }
}

function createInMenuFolder() {
  const dirPath = folderMenu.value?.path ?? ''
  folderMenu.value = null
  void requestCreateFile(dirPath)
}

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

function countFiles(nodes: TreeNode[]): number {
  return nodes.reduce((total, node) => total + (node.kind === 'file' ? 1 : countFiles(node.children)), 0)
}

/**
 * 删除前弹出 Element Plus 确认框；确认后调用删除 API 并移除节点，取消则不改动。
 * @param node 目标文件树节点
 * @return void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
async function requestDelete(node: TreeNode) {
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
      <span class="file-count">{{ t('cd.fileCount', { count: fileCount }) }}</span>
    </div>
    <div class="tree-actions">
      <button type="button" class="tree-create-btn" data-testid="create-file" :disabled="creatingFile" @click="requestCreateFile()">{{ t('cd.newFile') }}</button>
      <button type="button" class="tree-create-btn" data-testid="tree-upload-entry" :title="t('cd.uploadTitle')" @click="emit('upload')">{{ t('cd.uploadEntry') }}</button>
    </div>
    <div class="tree-search">
      <input v-model="searchQuery" type="text" :placeholder="t('cd.searchPlaceholder')" :aria-label="t('cd.searchAria')" data-testid="file-search-input" />
      <button v-if="searchQuery" type="button" :aria-label="t('cd.clearSearchAria')" @click="searchQuery = ''">×</button>
    </div>
    <p v-if="searchQuery.trim() && !filteredFileTree.length" class="tree-empty-hint">{{ t('cd.noMatch', { query: searchQuery.trim() }) }}</p>
    <ul class="tree-root" role="tree" :aria-label="t('cd.fileTreeAria', { id: props.workspaceId })">
      <FileTreeNode v-for="node in filteredFileTree" :key="node.id" :node="node" :depth="0" :active-file-id="activeFileId" @select="store.selectFile" @remove="requestDelete" @folder-contextmenu="openFolderMenu" />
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
.panel-heading { display: flex; align-items: end; justify-content: space-between; gap: 0.5rem; padding: 1rem; border-bottom: 1px solid var(--color-border); }
.panel-kicker { color: var(--color-accent); font-size: 0.6rem; font-weight: 800; letter-spacing: 0.12em; }
.panel-heading h2 { margin: 0.35rem 0 0; color: var(--color-text-primary); font-size: 0.95rem; }
.tree-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 0.4rem; padding: 0.55rem 0.6rem 0; }
.tree-actions .tree-create-btn { padding: 0.32rem 0.4rem; }
.file-count { color: var(--color-text-muted); font-size: 0.65rem; }
.tree-create-btn { padding: 0.25rem 0.5rem; border: 1px solid var(--color-border-strong); border-radius: var(--radius-sm); background: transparent; color: var(--color-accent); cursor: pointer; font-size: 0.68rem; font-weight: 700; white-space: nowrap; }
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
.tree-root { display: grid; align-content: start; gap: 0.1rem; min-height: 0; margin: 0; padding: 0.6rem; overflow: auto; }
.tree-footer { display: flex; justify-content: space-between; margin-top: auto; padding: 0.8rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.65rem; }
</style>

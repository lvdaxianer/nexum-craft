<script setup lang="ts">
import { computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { storeToRefs } from 'pinia'
import { useCodingStore, type FileTreeNode as TreeNode } from '../stores/coding.store'
import FileTreeNode from './FileTreeNode.vue'

interface Props { workspaceId: string }
const props = defineProps<Props>()
const store = useCodingStore()
const { activeFileId, fileTree } = storeToRefs(store)
const fileCount = computed(() => countFiles(fileTree.value))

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
    await ElMessageBox.confirm(`确认删除 ${node.kind === 'folder' ? '目录' : '文件'} “${node.path}”？`, '删除确认', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return
  }
  try {
    await store.deleteNode(node)
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '删除失败，请重试。')
  }
}
</script>

<template>
  <section class="file-tree panel-surface" aria-labelledby="file-tree-title">
    <div class="panel-heading">
      <div><span class="panel-kicker">WORKSPACE FILES</span><h2 id="file-tree-title">文件树</h2></div>
      <span class="file-count">{{ fileCount }} files</span>
    </div>
    <ul class="tree-root" role="tree" :aria-label="`${props.workspaceId} 文件树`">
      <FileTreeNode v-for="node in fileTree" :key="node.id" :node="node" :depth="0" :active-file-id="activeFileId" @select="store.selectFile" @remove="requestDelete" />
    </ul>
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
.tree-root { display: grid; align-content: start; gap: 0.1rem; min-height: 0; margin: 0; padding: 0.6rem; overflow: auto; }
.tree-footer { display: flex; justify-content: space-between; margin-top: auto; padding: 0.8rem 1rem; border-top: 1px solid var(--color-border); color: var(--color-text-muted); font-size: 0.65rem; }
</style>

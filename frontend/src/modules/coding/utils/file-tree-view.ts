import type { ComputedRef, InjectionKey } from 'vue'
import type { CodingFile, FileSaveStatus } from '../api'
import type { FileTreeNode } from '../stores/coding.store'

/**
 * 文件树展示视图节点：displayName 用于合并标签，name/path/id 始终保留真实最深节点信息。
 */
export interface FileTreeViewNode {
  id: string
  path: string
  name: string
  displayName: string
  kind: CodingFile['kind']
  binary?: boolean
  language?: string
  saveStatus?: FileSaveStatus
  children: FileTreeViewNode[]
}

/**
 * 注入键：按真实路径查找视图节点的只读映射（避免层层传递大节点对象）。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export const FILE_TREE_VIEW_MAP_KEY: InjectionKey<ComputedRef<Map<string, FileTreeViewNode>>> =
  Symbol('file-tree-view-map')

/**
 * 注入键：当前可见的已展开真实目录路径集合。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export const FILE_TREE_EXPANDED_SET_KEY: InjectionKey<ComputedRef<Set<string>>> =
  Symbol('file-tree-expanded-set')

/**
 * 文件树展开状态 localStorage 键前缀。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export const FILE_TREE_EXPANDED_STORAGE_PREFIX = 'nexum.fileTree.expanded.'

const SINGLE_CHILD_COUNT = 1

/**
 * 将 store 文件树转换为单链目录合并后的展示树（不修改原 store 对象）。
 *
 * @param nodes 原始文件树节点
 * @returns 展示树视图节点列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function buildCompactFileTree(nodes: FileTreeNode[]): FileTreeViewNode[] {
  return nodes.map((node) => compactNode(node))
}

/**
 * 过滤展示树：目录名、合并标签或完整路径命中时保留分支，否则递归保留含匹配后代的子集。
 *
 * @param nodes 展示树节点
 * @param keyword 搜索关键字（忽略大小写）
 * @returns 过滤后的展示树
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function filterFileTreeView(nodes: FileTreeViewNode[], keyword: string): FileTreeViewNode[] {
  const query = keyword.trim().toLowerCase()
  // 空白关键字直接返回原展示树，不构造多余副本。
  if (!query) return nodes
  return nodes.flatMap((node) => filterViewNode(node, query))
}

/**
 * 收集展示树中全部目录的真实路径（供搜索时临时展开匹配分支）。
 *
 * @param nodes 展示树节点列表
 * @returns 所有目录真实路径
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function collectFolderPaths(nodes: FileTreeViewNode[]): string[] {
  return nodes.flatMap((node) => node.kind === 'folder'
    ? [node.path, ...collectFolderPaths(node.children)]
    : [])
}

/**
 * 计算文件完整相对路径的祖先目录路径列表（不含文件自身）。
 *
 * @param filePath 文件相对路径
 * @returns 从根到父目录的路径数组
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function findAncestorFolderPaths(filePath: string): string[] {
  const segments = filePath.split('/').filter((segment) => segment.length > 0)
  const folderCount = Math.max(0, segments.length - 1)
  return Array.from({ length: folderCount }, (_, index) => segments.slice(0, index + 1).join('/'))
}

/**
 * 判断文件夹是否为单子目录链可继续向下合并的节点。
 *
 * @param node 原始文件树节点
 * @returns 恰好只有一个子目录时返回 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isSingleFolderChain(node: FileTreeNode): boolean {
  const onlyChild = node.kind === 'folder' && node.children.length === SINGLE_CHILD_COUNT
    ? node.children[0]
    : undefined
  return Boolean(onlyChild && onlyChild.kind === 'folder')
}

/**
 * 递归构造单个展示节点并在单链目录处向下合并。
 *
 * @param node 原始文件树节点
 * @returns 合并后的展示节点
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function compactNode(node: FileTreeNode): FileTreeViewNode {
  // 文件叶子节点直接映射为展示节点，无需执行目录链合并。
  if (node.kind !== 'folder') return toLeafViewNode(node)
  const labels = [node.name]
  let deepest = node
  while (isSingleFolderChain(deepest)) {
    const next = deepest.children[0]
    // 防御性退出：理论长度已校验为单子目录，仅兜底异常空数组。
    if (!next) break
    labels.push(next.name)
    deepest = next
  }
  return {
    id: deepest.id,
    path: deepest.path,
    name: deepest.name,
    displayName: labels.join(' / '),
    kind: 'folder',
    children: deepest.children.map((child) => compactNode(child)),
  }
}

/**
 * 文件节点转换为无子级的展示节点。
 *
 * @param node 原始文件节点
 * @returns 文件展示节点
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function toLeafViewNode(node: FileTreeNode): FileTreeViewNode {
  return {
    id: node.id,
    path: node.path,
    name: node.name,
    displayName: node.name,
    kind: 'file',
    binary: node.binary,
    language: node.language,
    saveStatus: node.saveStatus,
    children: [],
  }
}

/**
 * 过滤单个展示节点并保留必要父目录包装。
 *
 * @param node 展示节点
 * @param query 已转小写关键字
 * @returns 保留结果数组（不匹配且无匹配后代时为空数组）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function filterViewNode(node: FileTreeViewNode, query: string): FileTreeViewNode[] {
  const selfMatches = node.name.toLowerCase().includes(query)
    || node.displayName.toLowerCase().includes(query)
    || node.path.toLowerCase().includes(query)
  // 节点自身名称或完整路径命中时保留整个子分支。
  if (selfMatches) return [node]
  // 文件节点未命中时直接丢弃。
  if (node.kind !== 'folder') return []
  const children = node.children.flatMap((child) => filterViewNode(child, query))
  // 目录有匹配后代时仅返回裁剪后的子分支，无后代则整支丢弃。
  return children.length ? [{ ...node, children }] : []
}

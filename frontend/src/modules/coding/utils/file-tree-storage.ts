import { FILE_TREE_EXPANDED_STORAGE_PREFIX } from './file-tree-view'

const MAX_STORED_EXPANDED_ITEMS = 500

/**
 * 从本机读取某工作区的展开目录记忆（异常 JSON 或非法结构回退空数组）。
 *
 * @param workspaceId 工作区标识
 * @returns 已展开目录路径数组
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function readStoredExpanded(workspaceId: string): string[] {
  const raw = window.localStorage.getItem(storageKey(workspaceId))
  if (!raw) return []
  try {
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) return []
    return parsed.filter((item): item is string => typeof item === 'string').slice(0, MAX_STORED_EXPANDED_ITEMS)
  } catch (error) {
    if (error instanceof SyntaxError) return []
    throw error
  }
}

/**
 * 去重并夹紧长度后持久化展开集合到 localStorage，返回规范化数组供内存状态同步。
 * 本机存储配额受限时仍返回内存可用集合，不阻断文件树使用。
 *
 * @param workspaceId 工作区标识
 * @param paths 待保存的路径数组
 * @returns 规范化去重后的路径数组
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function writeStoredExpanded(workspaceId: string, paths: string[]): string[] {
  const deduped = Array.from(new Set(paths)).slice(0, MAX_STORED_EXPANDED_ITEMS)
  try {
    window.localStorage.setItem(storageKey(workspaceId), JSON.stringify(deduped))
  } catch (error) {
    // 浏览器配额异常时只降级持久化，当前会话内存中的展开状态仍可正常使用。
    if (error instanceof DOMException) return deduped
    throw error
  }
  return deduped
}

/**
 * 生成带工作区隔离的 localStorage 键名。
 *
 * @param workspaceId 工作区标识
 * @returns 完整存储键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function storageKey(workspaceId: string): string {
  return `${FILE_TREE_EXPANDED_STORAGE_PREFIX}${workspaceId}`
}

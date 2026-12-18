import type { ProjectRepositoryInput } from './api'

export interface ProjectRepositoryDraft extends ProjectRepositoryInput {
  id: string
  branch: string
  purpose: string
}

/**
 * 创建一个可编辑的 Git 仓库草稿。
 * @param id 草稿稳定标识
 * @returns Git 仓库草稿
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function createProjectRepositoryDraft(id: string): ProjectRepositoryDraft {
  return { id, source: '', branch: 'main', purpose: '' }
}

/**
 * 从仓库来源推导安全的本地目录名。
 * @param source Git 仓库地址
 * @returns `git/` 下的目录名或空字符串
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function deriveRepositoryDirectory(source: string): string {
  let value = source.trim()
  const queryIndex = value.search(/[?#]/)
  if (queryIndex >= 0) value = value.slice(0, queryIndex)
  value = value.replace(/\/+$/, '')
  const slashIndex = Math.max(value.lastIndexOf('/'), value.lastIndexOf(':'))
  let directory = value.slice(slashIndex + 1)
  if (directory.toLowerCase().endsWith('.git')) directory = directory.slice(0, -4)
  return isSafeRepositoryDirectory(directory) ? directory : ''
}

/**
 * 判断 Git 仓库草稿是否可以提交。
 * @param repository Git 仓库草稿
 * @returns 是否具备来源、分支和安全目录名
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function isProjectRepositoryDraftValid(repository: ProjectRepositoryDraft): boolean {
  return Boolean(repository.source.trim() && repository.branch.trim() && deriveRepositoryDirectory(repository.source))
}

/**
 * 将前端草稿转换为后端初始化请求字段。
 * @param repositories Git 仓库草稿
 * @returns 去除空白后的有序请求字段
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function toProjectRepositoryInputs(repositories: ProjectRepositoryDraft[]): ProjectRepositoryInput[] {
  return repositories.map((repository) => ({
    source: repository.source.trim(),
    branch: repository.branch.trim() || 'main',
    purpose: repository.purpose.trim() || undefined,
  }))
}

function isSafeRepositoryDirectory(value: string): boolean {
  return Boolean(value)
    && value !== '.'
    && value !== '..'
    && !value.includes('/')
    && !value.includes('\\')
    && !/[\u0000-\u001f]/.test(value)
}

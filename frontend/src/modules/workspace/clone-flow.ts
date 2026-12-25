import type { ProjectType } from '@/modules/project/stores/project.store'
import type { ProjectRepositoryRecord } from '@/modules/project/api'
import { deriveRepositoryDirectory } from '@/modules/project/repository-config'
import type { SourcePreparationRepository } from '@/modules/session/source-preparation'

type CloneWorkspaceType = 'git' | 'folder' | 'blank'

interface CloneWorkspaceInput {
  type: CloneWorkspaceType
  branch: string
}

interface CloneProjectInput {
  type: ProjectType
  source: string
  repositories?: ProjectRepositoryRecord[]
}

export interface WorkspaceCloneContext {
  mode: 'git' | 'workspace'
  dialogProjectType: 'git' | 'folder' | 'blank'
  source: string
  branch: string | undefined
  repositories: SourcePreparationRepository[]
}

/**
 * 根据工作区类型和项目来源决定克隆是否进入 Git 分支流程。
 * @param workspace 源工作区的类型和当前分支
 * @param project 所属项目的类型和来源地址
 * @returns 克隆表单和会话准备所需的来源上下文
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
export function resolveWorkspaceCloneContext(
  workspace: CloneWorkspaceInput,
  project: CloneProjectInput,
): WorkspaceCloneContext {
  const source = project.source.trim()
  const hasGitSource = workspace.type === 'git' && project.type === 'git' && Boolean(source)
  if (hasGitSource) {
    const repositories = project.repositories?.length
      ? project.repositories.map((repository) => ({
        source: repository.source,
        branch: repository.branch || workspace.branch,
        directoryName: repository.directoryName || deriveRepositoryDirectory(repository.source),
        purpose: repository.purpose ?? undefined,
        status: repository.status as SourcePreparationRepository['status'],
        errorCode: repository.errorCode ?? undefined,
        errorMessage: repository.errorMessage ?? undefined,
        retryable: repository.retryable,
      }))
      : [{ source, branch: workspace.branch, directoryName: deriveRepositoryDirectory(source) }]
    return { mode: 'git', dialogProjectType: 'git', source, branch: workspace.branch, repositories }
  }
  return { mode: 'workspace', dialogProjectType: 'folder', source: '', branch: undefined, repositories: [] }
}

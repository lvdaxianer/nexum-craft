import { describe, expect, it } from 'vitest'
import { resolveWorkspaceCloneContext } from './clone-flow'

describe('workspace clone context', () => {
  it('enables branch selection when a Git workspace has a source address', () => {
    expect(resolveWorkspaceCloneContext(
      { type: 'git', branch: 'develop' },
      { type: 'git', source: 'https://gitee.com/team/app.git' },
    )).toEqual({ mode: 'git', dialogProjectType: 'git', source: 'https://gitee.com/team/app.git', branch: 'develop', repositories: [
      { source: 'https://gitee.com/team/app.git', branch: 'develop', directoryName: 'app' },
    ] })
  })

  it('turns a Git project without a source address into a workspace-only clone', () => {
    expect(resolveWorkspaceCloneContext(
      { type: 'git', branch: 'develop' },
      { type: 'git', source: '  ' },
    )).toEqual({ mode: 'workspace', dialogProjectType: 'folder', source: '', branch: undefined, repositories: [] })
  })

  it('does not expose Git branch behavior for non-Git workspaces', () => {
    expect(resolveWorkspaceCloneContext(
      { type: 'folder', branch: '无 Git 分支' },
      { type: 'folder', source: '/data/materials' },
    )).toEqual({ mode: 'workspace', dialogProjectType: 'folder', source: '', branch: undefined, repositories: [] })
  })

  it('preserves every project repository for the cloned workspace task', () => {
    const context = resolveWorkspaceCloneContext(
      { type: 'git', branch: 'release' },
      {
        type: 'git',
        source: 'https://gitee.com/team/app.git',
        repositories: [
          { source: 'https://gitee.com/team/app.git', branch: 'main', directoryName: 'app' },
          { source: 'https://gitee.com/team/api.git', branch: 'develop', directoryName: 'api' },
        ],
      },
    )
    expect(context.repositories).toEqual([
      { source: 'https://gitee.com/team/app.git', branch: 'main', directoryName: 'app', purpose: undefined, errorCode: undefined, errorMessage: undefined, retryable: undefined, status: undefined },
      { source: 'https://gitee.com/team/api.git', branch: 'develop', directoryName: 'api', purpose: undefined, errorCode: undefined, errorMessage: undefined, retryable: undefined, status: undefined },
    ])
  })
})

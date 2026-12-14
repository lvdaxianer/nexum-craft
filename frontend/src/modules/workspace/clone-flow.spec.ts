import { describe, expect, it } from 'vitest'
import { resolveWorkspaceCloneContext } from './clone-flow'

describe('workspace clone context', () => {
  it('enables branch selection when a Git workspace has a source address', () => {
    expect(resolveWorkspaceCloneContext(
      { type: 'git', branch: 'develop' },
      { type: 'git', source: 'https://gitee.com/team/app.git' },
    )).toEqual({ mode: 'git', dialogProjectType: 'git', source: 'https://gitee.com/team/app.git', branch: 'develop' })
  })

  it('turns a Git project without a source address into a workspace-only clone', () => {
    expect(resolveWorkspaceCloneContext(
      { type: 'git', branch: 'develop' },
      { type: 'git', source: '  ' },
    )).toEqual({ mode: 'workspace', dialogProjectType: 'folder', source: '', branch: undefined })
  })

  it('does not expose Git branch behavior for non-Git workspaces', () => {
    expect(resolveWorkspaceCloneContext(
      { type: 'folder', branch: '无 Git 分支' },
      { type: 'folder', source: '/data/materials' },
    )).toEqual({ mode: 'workspace', dialogProjectType: 'folder', source: '', branch: undefined })
  })
})

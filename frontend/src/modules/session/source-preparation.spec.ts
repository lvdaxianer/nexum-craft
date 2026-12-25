import { describe, expect, it } from 'vitest'
import {
  buildSourcePreparationMessage,
  ensureSourcePreparation,
  readSourcePreparation,
  retryFailedSourcePreparation,
  saveSourcePreparation,
  sendStoredSourcePreparation,
  updateSourcePreparationStatus,
  type SourcePreparationInput,
} from './source-preparation'

describe('source preparation message', () => {
  it('seeds a new workspace from SessionBinding repositories without overwriting a queued task', () => {
    expect(ensureSourcePreparation('workspace-binding', [
      { source: 'https://git.example.com/team/app.git', branch: 'main', directoryName: 'app', status: 'PENDING' },
    ])).toBe(true)
    expect(readSourcePreparation('workspace-binding')).toEqual({ repositories: [
      { source: 'https://git.example.com/team/app.git', branch: 'main', directoryName: 'app', status: 'PENDING' },
    ] })

    expect(ensureSourcePreparation('workspace-binding', [
      { source: 'https://git.example.com/team/other.git', branch: 'main', directoryName: 'other', status: 'PENDING' },
    ])).toBe(false)
    expect(readSourcePreparation('workspace-binding')?.repositories?.[0]?.directoryName).toBe('app')
  })
  it('builds a branch-aware Git instruction for a new session', () => {
    expect(buildSourcePreparationMessage({ source: 'https://git.example.com/team/app.git', branch: 'origin/develop' })).toBe(
      '请将 Git 仓库 https://git.example.com/team/app.git 克隆到当前工作区，并切换到 origin/develop 分支。完成后报告执行结果。',
    )
  })

  it('does not create a Git instruction without a Git source', () => {
    expect(buildSourcePreparationMessage({ source: '', branch: '无 Git 分支' })).toBe('')
  })

  it('builds ordered instructions for each repository under its own git directory', () => {
    const input: SourcePreparationInput = {
      repositories: [
        {
          source: 'https://git.example.com/team/frontend.git',
          branch: 'main',
          directoryName: 'frontend',
        },
        {
          source: 'https://git.example.com/team/backend.git',
          branch: 'develop',
          directoryName: 'backend',
        },
      ],
    }

    expect(buildSourcePreparationMessage(input)).toBe(
      '请按顺序准备以下 Git 仓库，每个仓库独立处理并报告结果：\n'
      + '1. 将 https://git.example.com/team/frontend.git 克隆到当前工作区的 git/frontend/，并切换到 main 分支。\n'
      + '2. 将 https://git.example.com/team/backend.git 克隆到当前工作区的 git/backend/，并切换到 develop 分支。\n'
      + '如果目标目录已存在且不是对应的有效 Git 工作树，不要覆盖，标记该仓库为失败并报告错误。A、B 成功时保留成功结果；失败时只重试失败仓库。',
    )
  })

  it('includes only failed repositories when retrying a partial preparation', () => {
    expect(buildSourcePreparationMessage({
      repositories: [
        { source: 'https://git.example.com/team/frontend.git', branch: 'main', directoryName: 'frontend', status: 'READY' },
        { source: 'https://git.example.com/team/backend.git', branch: 'develop', directoryName: 'backend', status: 'READY' },
        { source: 'https://git.example.com/team/api.git', branch: 'release', directoryName: 'api', status: 'FAILED', errorCode: 'GIT_AUTH_FAILED', retryable: true },
      ],
    })).toContain('1. 将 https://git.example.com/team/api.git 克隆到当前工作区的 git/api/，并切换到 release 分支。')
    expect(buildSourcePreparationMessage({
      repositories: [
        { source: 'https://git.example.com/team/frontend.git', branch: 'main', directoryName: 'frontend', status: 'READY' },
        { source: 'https://git.example.com/team/backend.git', branch: 'develop', directoryName: 'backend', status: 'READY' },
        { source: 'https://git.example.com/team/api.git', branch: 'release', directoryName: 'api', status: 'FAILED', errorCode: 'GIT_AUTH_FAILED', retryable: true },
      ],
    })).not.toContain('frontend.git')
  })

  it('does not send a Git instruction when the cloned workspace has no source address', async () => {
    saveSourcePreparation('workspace-local-copy', { source: '  ', branch: 'develop' })
    const sendMessage = vi.fn().mockResolvedValue(undefined)

    await expect(sendStoredSourcePreparation('workspace-local-copy', 'session-local-copy', sendMessage)).resolves.toBe(false)

    expect(sendMessage).not.toHaveBeenCalled()
    expect(readSourcePreparation('workspace-local-copy')).toBeNull()
  })

  it('sends the pending preparation once and clears it after success', async () => {
    saveSourcePreparation('workspace-1', { source: 'https://git.example.com/team/app.git', branch: 'origin/develop' })
    const sendMessage = vi.fn().mockResolvedValue(undefined)

    await expect(sendStoredSourcePreparation('workspace-1', 'session-1', sendMessage)).resolves.toBe(true)

    expect(sendMessage).toHaveBeenCalledWith({
      sessionID: 'session-1',
      text: '请将 Git 仓库 https://git.example.com/team/app.git 克隆到当前工作区，并切换到 origin/develop 分支。完成后报告执行结果。',
    })
    expect(readSourcePreparation('workspace-1')).toBeNull()

    await expect(sendStoredSourcePreparation('workspace-1', 'session-1', sendMessage)).resolves.toBe(false)
    expect(sendMessage).toHaveBeenCalledTimes(1)
  })

  it('keeps the pending preparation when sending fails', async () => {
    saveSourcePreparation('workspace-2', { source: 'https://git.example.com/team/app.git', branch: 'main' })
    const sendMessage = vi.fn().mockRejectedValue(new Error('offline'))

    await expect(sendStoredSourcePreparation('workspace-2', 'session-2', sendMessage)).rejects.toThrow('offline')
    expect(readSourcePreparation('workspace-2')).toEqual({ source: 'https://git.example.com/team/app.git', branch: 'main' })
  })

  it('keeps multi-repository progress and retries only the failed repository', async () => {
    saveSourcePreparation('workspace-3', {
      repositories: [
        { source: 'https://git.example.com/team/frontend.git', branch: 'main', directoryName: 'frontend' },
        { source: 'https://git.example.com/team/backend.git', branch: 'develop', directoryName: 'backend' },
        { source: 'https://git.example.com/team/api.git', branch: 'release', directoryName: 'api' },
      ],
    })
    const sendMessage = vi.fn().mockResolvedValue(undefined)

    await expect(sendStoredSourcePreparation('workspace-3', 'session-3', sendMessage)).resolves.toBe(true)
    expect(readSourcePreparation('workspace-3')?.repositories?.map((repository) => repository.status)).toEqual([
      'PROCESSING', 'PROCESSING', 'PROCESSING',
    ])
    await expect(sendStoredSourcePreparation('workspace-3', 'session-3', sendMessage)).resolves.toBe(false)

    updateSourcePreparationStatus('workspace-3', 'frontend', { status: 'READY' })
    updateSourcePreparationStatus('workspace-3', 'backend', { status: 'READY' })
    updateSourcePreparationStatus('workspace-3', 'api', {
      status: 'FAILED', errorCode: 'GIT_AUTH_FAILED', errorMessage: '凭据无效', retryable: true,
    })
    await expect(retryFailedSourcePreparation('workspace-3', 'session-3', sendMessage)).resolves.toBe(true)

    const lastMessage = sendMessage.mock.calls.at(-1)?.[0]
    expect(lastMessage).toEqual({
      sessionID: 'session-3',
      text: expect.stringContaining('https://git.example.com/team/api.git'),
    })
    expect(lastMessage.text).not.toContain('frontend.git')
  })
})

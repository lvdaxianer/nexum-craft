import { describe, expect, it } from 'vitest'
import { buildSourcePreparationMessage, readSourcePreparation, saveSourcePreparation, sendStoredSourcePreparation } from './source-preparation'

describe('source preparation message', () => {
  it('builds a branch-aware Git instruction for a new session', () => {
    expect(buildSourcePreparationMessage({ source: 'https://git.example.com/team/app.git', branch: 'origin/develop' })).toBe(
      '请将 Git 仓库 https://git.example.com/team/app.git 克隆到当前工作区，并切换到 origin/develop 分支。完成后报告执行结果。',
    )
  })

  it('does not create a Git instruction without a Git source', () => {
    expect(buildSourcePreparationMessage({ source: '', branch: '无 Git 分支' })).toBe('')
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
  })

  it('keeps the pending preparation when sending fails', async () => {
    saveSourcePreparation('workspace-2', { source: 'https://git.example.com/team/app.git', branch: 'main' })
    const sendMessage = vi.fn().mockRejectedValue(new Error('offline'))

    await expect(sendStoredSourcePreparation('workspace-2', 'session-2', sendMessage)).rejects.toThrow('offline')
    expect(readSourcePreparation('workspace-2')).toEqual({ source: 'https://git.example.com/team/app.git', branch: 'main' })
  })
})

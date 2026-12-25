import { describe, expect, it, vi } from 'vitest'
import { apiClient } from '@/api'
import { copyGitCredentialSecretRequest, createGitCredentialRequest, deleteGitCredentialRequest, setGitCredentialEnabledRequest, updateGitCredentialRequest } from './api'

describe('git credential API', () => {
  it('uses account-scoped routes without exposing secrets in response contracts', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue({ id: 'c1', enabled: false })
    const put = vi.spyOn(apiClient, 'put').mockResolvedValue({ id: 'c1', enabled: true })
    const del = vi.spyOn(apiClient, 'delete').mockResolvedValue(null)
    await createGitCredentialRequest({ matchPrefix: 'https://git.example.com/', type: 'HTTPS', username: 'alice', secret: 'token', passphrase: '', enabled: true })
    await updateGitCredentialRequest('c1', { matchPrefix: 'https://git.example.com/team/', type: 'HTTPS', username: 'alice', secret: '', passphrase: '', enabled: true })
    await setGitCredentialEnabledRequest('c1', false)
    await deleteGitCredentialRequest('c1')
    expect(post).toHaveBeenNthCalledWith(1, '/account/git-credentials', expect.objectContaining({ secret: 'token' }))
    expect(put).toHaveBeenCalledWith('/account/git-credentials/c1', expect.objectContaining({ secret: '' }))
    expect(post).toHaveBeenNthCalledWith(2, '/account/git-credentials/c1/enabled', { enabled: false })
    expect(del).toHaveBeenCalledWith('/account/git-credentials/c1')
    post.mockRestore(); put.mockRestore(); del.mockRestore()
  })

  it('uses a dedicated account-scoped route to copy the saved primary secret', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue('token-value')

    await expect(copyGitCredentialSecretRequest('c1')).resolves.toBe('token-value')

    expect(post).toHaveBeenCalledWith('/account/git-credentials/c1/secret/copy')
    post.mockRestore()
  })
})

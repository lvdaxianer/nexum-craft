import { afterEach, describe, expect, it, vi } from 'vitest'
import { apiClient } from './index'
import { loginRequest } from '@/modules/auth/api'
import { clearPasswordKeyCache, encryptPassword, type PasswordKeyResponse } from './password-crypto'

const PUBLIC_KEY = 'MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAs0LKGT/Ei1z2uLrenFCIbX7oy7E/oIIvZR8Q55LhE8GQ0kf6vxIEFSzi9rqQmsM9E01EWRmzrkM5sFvm5OGa8BQOcIkLpGF3ZA2279hB8iNb3TBva39SkD3K93MGhn7rnDoR223+NaopTSn18AL6DqA4vSt8jR25eYQsvQdhasS3fZ2mcQOntePjyADrC9NYnLinj9KoUa9hsJdtCdIifzwpNfNgZhjNte1XQGzraULudEgTGu1XEgO7niyvch26dOvplsIfkv98gC1KJl6kqWjlUG5MqvtT+j5Zvx24a9zk+LKKFzrkCVlmCdckrPq2QIfkOe8WltE3nrEq5zjRFQIDAQAB'
const key: PasswordKeyResponse = { keyId: 'test-key', algorithm: 'RSA-OAEP-256', publicKey: PUBLIC_KEY }

describe('password crypto', () => {
  afterEach(() => {
    clearPasswordKeyCache()
    vi.restoreAllMocks()
  })

  it('encrypts the password without putting plaintext in the payload', async () => {
    const password = 'Thing@123456'

    const encrypted = await encryptPassword(password, key)

    expect(encrypted.keyId).toBe('test-key')
    expect(encrypted.ciphertext).not.toContain(password)
    expect(encrypted.encryptedKey).not.toContain(password)
    expect(encrypted.iv).toMatch(/^[A-Za-z0-9+/]+=*$/)
    expect(encrypted.ciphertext).toMatch(/^[A-Za-z0-9+/]+=*$/)
    expect(encrypted.encryptedKey).toMatch(/^[A-Za-z0-9+/]+=*$/)
  })

  it('converts login requests before the API client receives the body', async () => {
    const post = vi.spyOn(apiClient, 'post').mockResolvedValue({
      accessToken: 'token',
      expiresAt: 'later',
      user: { id: '1', username: 'admin', displayName: '管理员', departmentName: '平台', roleNames: [], permissionCodes: [] },
    } as never)
    vi.spyOn(apiClient, 'get').mockResolvedValue(key as never)

    await loginRequest({
      username: 'admin',
      password: 'Thing@123456',
      captchaId: 'captcha',
      captchaCode: 'ABCD',
      rememberMe: false,
    })

    const requestBody = post.mock.calls[0]?.[1] as { password: EncryptedPasswordLike }
    expect(requestBody.password).toMatchObject({ keyId: 'test-key' })
    expect(JSON.stringify(requestBody)).not.toContain('Thing@123456')
  })
})

interface EncryptedPasswordLike {
  keyId: string
  encryptedKey: string
  iv: string
  ciphertext: string
}

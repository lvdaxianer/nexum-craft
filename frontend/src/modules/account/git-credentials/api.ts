import { apiClient } from '@/api'

export type GitCredentialType = 'SSH' | 'HTTPS'

export interface GitCredentialSummary {
  id: string
  matchPrefix: string
  type: GitCredentialType
  username: string
  enabled: boolean
  secretConfigured: boolean
  passphraseConfigured: boolean
  updatedAt: string
}

export interface GitCredentialInput {
  matchPrefix: string
  type: GitCredentialType
  username: string
  secret: string
  passphrase: string
  enabled: boolean
}

export interface GitCommitIdentity {
  gitName: string
  gitEmail: string
  userDisplayName: string
  userEmail: string
  resolvedName: string
  resolvedEmail: string
}

export interface GitCommitIdentityInput {
  gitName: string
  gitEmail: string
}

const credentialsPath = '/account/git-credentials'
const identityPath = '/account/git-identity'

export function getGitCommitIdentityRequest() {
  return apiClient.get<GitCommitIdentity>(identityPath)
}

export function updateGitCommitIdentityRequest(input: GitCommitIdentityInput) {
  return apiClient.put<GitCommitIdentity, GitCommitIdentityInput>(identityPath, input)
}

export function listGitCredentialsRequest() {
  return apiClient.get<GitCredentialSummary[]>(credentialsPath)
}

export function createGitCredentialRequest(input: GitCredentialInput) {
  return apiClient.post<GitCredentialSummary, GitCredentialInput>(credentialsPath, input)
}

export function updateGitCredentialRequest(id: string, input: GitCredentialInput) {
  return apiClient.put<GitCredentialSummary, GitCredentialInput>(`${credentialsPath}/${encodeURIComponent(id)}`, input)
}

/**
 * 请求当前用户凭据的主密钥用于复制。
 *
 * @param id Git 凭据标识
 * @returns 解密后的主密钥
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
export function copyGitCredentialSecretRequest(id: string) {
  return apiClient.post<string>(`${credentialsPath}/${encodeURIComponent(id)}/secret/copy`)
}

export function setGitCredentialEnabledRequest(id: string, enabled: boolean) {
  return apiClient.post<GitCredentialSummary, { enabled: boolean }>(
    `${credentialsPath}/${encodeURIComponent(id)}/enabled`,
    { enabled },
  )
}

export function deleteGitCredentialRequest(id: string) {
  return apiClient.delete<null>(`${credentialsPath}/${encodeURIComponent(id)}`).then(() => undefined)
}

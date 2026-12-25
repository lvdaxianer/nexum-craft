import { apiClient } from '@/api'

export type GitCredentialType = 'SSH' | 'HTTPS'
export interface GitCredentialSummary { id: string; matchPrefix: string; type: GitCredentialType; username: string; enabled: boolean; secretConfigured: boolean; passphraseConfigured: boolean; updatedAt: string }
export interface GitCredentialInput { matchPrefix: string; type: GitCredentialType; username: string; secret: string; passphrase: string; enabled: boolean }
const credentialsPath = '/account/git-credentials'
export function listGitCredentialsRequest() { return apiClient.get<GitCredentialSummary[]>(credentialsPath) }
export function createGitCredentialRequest(input: GitCredentialInput) { return apiClient.post<GitCredentialSummary, GitCredentialInput>(credentialsPath, input) }
export function updateGitCredentialRequest(id: string, input: GitCredentialInput) { return apiClient.put<GitCredentialSummary, GitCredentialInput>(`${credentialsPath}/${encodeURIComponent(id)}`, input) }
export function setGitCredentialEnabledRequest(id: string, enabled: boolean) { return apiClient.post<GitCredentialSummary, { enabled: boolean }>(`${credentialsPath}/${encodeURIComponent(id)}/enabled`, { enabled }) }
export function deleteGitCredentialRequest(id: string) { return apiClient.delete<null>(`${credentialsPath}/${encodeURIComponent(id)}`).then(() => undefined) }

import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import {
  copyGitCredentialSecretRequest,
  createGitCredentialRequest,
  deleteGitCredentialRequest,
  getGitCommitIdentityRequest,
  listGitCredentialsRequest,
  setGitCredentialEnabledRequest,
  updateGitCommitIdentityRequest,
  updateGitCredentialRequest,
  type GitCommitIdentity,
  type GitCommitIdentityInput,
  type GitCredentialInput,
  type GitCredentialSummary,
} from '../api'

export const useGitCredentialsStore = defineStore('git-credentials', () => {
  const items = shallowRef<GitCredentialSummary[]>([])
  const isLoading = shallowRef(false)
  const loaded = shallowRef(false)
  const identity = shallowRef<GitCommitIdentity | null>(null)
  const identityLoading = shallowRef(false)
  const identityLoaded = shallowRef(false)
  const hasItems = computed(() => items.value.length > 0)

  const findById = (id: string | null) => id ? items.value.find((item) => item.id === id) : undefined

  const replaceItem = (next: GitCredentialSummary) => {
    items.value = items.value.map((item) => item.id === next.id ? next : item)
    return next
  }

  async function load(force = false) {
    if (loaded.value && !force) return items.value
    isLoading.value = true
    try {
      if (isHttpApiMode) items.value = await listGitCredentialsRequest()
      loaded.value = true
      return items.value
    } finally {
      isLoading.value = false
    }
  }

  async function loadIdentity(force = false) {
    if (identityLoaded.value && !force && identity.value) return identity.value
    identityLoading.value = true
    try {
      identity.value = isHttpApiMode
        ? await getGitCommitIdentityRequest()
        : {
            gitName: '',
            gitEmail: '',
            userDisplayName: '当前用户',
            userEmail: '',
            resolvedName: '当前用户',
            resolvedEmail: '',
          }
      identityLoaded.value = true
      return identity.value
    } finally {
      identityLoading.value = false
    }
  }

  async function updateIdentity(input: GitCommitIdentityInput) {
    const updated = isHttpApiMode
      ? await updateGitCommitIdentityRequest(input)
      : {
          ...identity.value,
          gitName: input.gitName.trim(),
          gitEmail: input.gitEmail.trim(),
          resolvedName: input.gitName.trim() || identity.value?.userDisplayName || '',
          resolvedEmail: input.gitEmail.trim() || identity.value?.userEmail || '',
        } as GitCommitIdentity
    identity.value = updated
    identityLoaded.value = true
    return updated
  }

  async function create(input: GitCredentialInput) {
    const created: GitCredentialSummary = isHttpApiMode
      ? await createGitCredentialRequest(input)
      : {
          id: `mock-${Date.now()}`,
          matchPrefix: input.matchPrefix.trim(),
          type: input.type,
          username: input.username.trim(),
          enabled: input.enabled,
          secretConfigured: Boolean(input.secret),
          passphraseConfigured: Boolean(input.passphrase),
          updatedAt: new Date().toISOString(),
        }
    items.value = [created, ...items.value]
    loaded.value = true
    return created
  }

  async function update(id: string, input: GitCredentialInput) {
    const existing = findById(id)
    const updated: GitCredentialSummary = isHttpApiMode
      ? await updateGitCredentialRequest(id, input)
      : {
          ...existing,
          id,
          matchPrefix: input.matchPrefix.trim(),
          type: input.type,
          username: input.username.trim(),
          enabled: input.enabled,
          secretConfigured: Boolean(input.secret) || Boolean(existing?.secretConfigured),
          passphraseConfigured: Boolean(input.passphrase) || Boolean(existing?.passphraseConfigured),
          updatedAt: new Date().toISOString(),
        }
    return replaceItem(updated)
  }

  /**
   * 请求当前用户凭据的主密钥，不在 store 中持久化明文。
   *
   * @param id Git 凭据标识
   * @returns 解密后的主密钥
   * @author lvdaxianer@yeah.net
   * @date 2026-12-25
   */
  async function copySecret(id: string) {
    if (!isHttpApiMode) throw new Error('Git 凭据复制需要连接平台服务。')
    return copyGitCredentialSecretRequest(id)
  }

  async function setEnabled(id: string, enabled: boolean) {
    if (isHttpApiMode) return replaceItem(await setGitCredentialEnabledRequest(id, enabled))
    const existing = findById(id)
    if (!existing) throw new Error('Git credential not found')
    return replaceItem({ ...existing, enabled, updatedAt: new Date().toISOString() })
  }

  async function remove(id: string) {
    if (isHttpApiMode) await deleteGitCredentialRequest(id)
    items.value = items.value.filter((item) => item.id !== id)
  }

  function reset() {
    items.value = []
    loaded.value = false
    isLoading.value = false
    identity.value = null
    identityLoaded.value = false
    identityLoading.value = false
  }

  return {
    items, isLoading, loaded, hasItems, findById, load, create, update, copySecret, setEnabled, remove,
    identity, identityLoading, identityLoaded, loadIdentity, updateIdentity, reset,
  }
})

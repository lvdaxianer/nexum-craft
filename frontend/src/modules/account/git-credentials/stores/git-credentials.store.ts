import { computed, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import { isHttpApiMode } from '@/api'
import { copyGitCredentialSecretRequest, createGitCredentialRequest, deleteGitCredentialRequest, listGitCredentialsRequest, setGitCredentialEnabledRequest, updateGitCredentialRequest, type GitCredentialInput, type GitCredentialSummary } from '../api'

export const useGitCredentialsStore = defineStore('git-credentials', () => {
  const items = shallowRef<GitCredentialSummary[]>([])
  const isLoading = shallowRef(false)
  const loaded = shallowRef(false)
  const hasItems = computed(() => items.value.length > 0)
  const findById = (id: string | null) => id ? items.value.find((item) => item.id === id) : undefined
  const replaceItem = (next: GitCredentialSummary) => { items.value = items.value.map((item) => item.id === next.id ? next : item); return next }
  async function load(force = false) { if (loaded.value && !force) return items.value; isLoading.value = true; try { if (isHttpApiMode) items.value = await listGitCredentialsRequest(); loaded.value = true; return items.value } finally { isLoading.value = false } }
  async function create(input: GitCredentialInput) { const created = isHttpApiMode ? await createGitCredentialRequest(input) : { id: `mock-${Date.now()}`, matchPrefix: input.matchPrefix.trim(), type: input.type, username: input.username.trim(), enabled: input.enabled, secretConfigured: Boolean(input.secret), passphraseConfigured: Boolean(input.passphrase), updatedAt: new Date().toISOString() }; items.value = [created, ...items.value]; loaded.value = true; return created }
  async function update(id: string, input: GitCredentialInput) { const existing = findById(id); const updated = isHttpApiMode ? await updateGitCredentialRequest(id, input) : { ...existing, id, matchPrefix: input.matchPrefix.trim(), type: input.type, username: input.username.trim(), enabled: input.enabled, secretConfigured: Boolean(input.secret) || Boolean(existing?.secretConfigured), passphraseConfigured: Boolean(input.passphrase) || Boolean(existing?.passphraseConfigured), updatedAt: new Date().toISOString() } as GitCredentialSummary; return replaceItem(updated) }
  /**
   * 请求当前用户凭据的主密钥，不在 store 中持久化明文。
   *
   * @param id Git 凭据标识
   * @returns 解密后的主密钥
   * @author lvdaxianer@yeah.net
   * @date 2026-12-25
   */
  async function copySecret(id: string) { if (!isHttpApiMode) throw new Error('Git 凭据复制需要连接平台服务。'); return copyGitCredentialSecretRequest(id) }
  async function setEnabled(id: string, enabled: boolean) { const updated = isHttpApiMode ? await setGitCredentialEnabledRequest(id, enabled) : { ...findById(id), id, enabled, updatedAt: new Date().toISOString() } as GitCredentialSummary; return replaceItem(updated) }
  async function remove(id: string) { if (isHttpApiMode) await deleteGitCredentialRequest(id); items.value = items.value.filter((item) => item.id !== id) }
  function reset() { items.value = []; loaded.value = false; isLoading.value = false }
  return { items, isLoading, loaded, hasItems, findById, load, create, update, copySecret, setEnabled, remove, reset }
})

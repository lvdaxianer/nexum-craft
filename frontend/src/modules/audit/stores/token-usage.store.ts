import { defineStore } from 'pinia'
import { shallowRef } from 'vue'
import { getTokenUsage, type TokenUsageQuery, type TokenUsageResponse } from '../api'
import { translate } from '@/i18n'

const DEFAULT_QUERY: TokenUsageQuery = { period: 'DAY', page: 1, pageSize: 5 }

function errorMessage(error: unknown) {
  return error instanceof Error ? error.message : translate('au.usageLoadFailed')
}

export const useTokenUsageStore = defineStore('token-usage', () => {
  const response = shallowRef<TokenUsageResponse | null>(null)
  const isRefreshing = shallowRef(false)
  const error = shallowRef('')
  const lastQuery = shallowRef<TokenUsageQuery>({ ...DEFAULT_QUERY })
  let requestSequence = 0

  async function loadUsage(query: TokenUsageQuery = lastQuery.value): Promise<boolean> {
    const nextQuery = { ...DEFAULT_QUERY, ...query }
    const currentSequence = ++requestSequence
    lastQuery.value = nextQuery
    isRefreshing.value = true
    error.value = ''

    try {
      const nextResponse = await getTokenUsage(nextQuery)
      if (currentSequence !== requestSequence) return false
      response.value = nextResponse
      return true
    } catch (cause) {
      if (currentSequence === requestSequence) error.value = errorMessage(cause)
      return false
    } finally {
      if (currentSequence === requestSequence) isRefreshing.value = false
    }
  }

  function retry() {
    return loadUsage(lastQuery.value)
  }

  return { errorMessage: error, isRefreshing, loadUsage, response, retry }
})

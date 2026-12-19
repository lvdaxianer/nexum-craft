import { defineStore } from 'pinia'
import { shallowRef } from 'vue'
import { createPageResult, type PageResult } from '@/api/pagination'
import { getAuditDetail, getAuditLogs, type AuditLogQuery, type AuditRecord } from '../api'
import { translate } from '@/i18n'

const PAGE_SIZE = 20

function getErrorMessage(error: unknown) {
  return error instanceof Error ? error.message : translate('au.loadFailed')
}

export const useAuditStore = defineStore('audit', () => {
  const auditPage = shallowRef<PageResult<AuditRecord>>(createPageResult([], 1, PAGE_SIZE))
  const selectedAudit = shallowRef<AuditRecord | undefined>()
  const errorMessage = shallowRef('')
  const isRefreshing = shallowRef(false)
  const isDetailRefreshing = shallowRef(false)
  let listSequence = 0
  let detailSequence = 0

  async function loadAudits(query: AuditLogQuery): Promise<boolean> {
    const sequence = ++listSequence
    isRefreshing.value = true
    errorMessage.value = ''
    try {
      const result = await getAuditLogs({ ...query, pageSize: query.pageSize ?? PAGE_SIZE })
      if (sequence !== listSequence) return false
      auditPage.value = result
      return true
    } catch (error) {
      if (sequence === listSequence) errorMessage.value = getErrorMessage(error)
      return false
    } finally {
      if (sequence === listSequence) isRefreshing.value = false
    }
  }

  async function selectAudit(id: string | null): Promise<boolean> {
    const sequence = ++detailSequence
    selectedAudit.value = undefined
    if (!id) return true
    isDetailRefreshing.value = true
    try {
      const result = await getAuditDetail(id)
      if (sequence !== detailSequence) return false
      selectedAudit.value = result
      return true
    } catch (error) {
      if (sequence === detailSequence) errorMessage.value = getErrorMessage(error)
      return false
    } finally {
      if (sequence === detailSequence) isDetailRefreshing.value = false
    }
  }

  return {
    auditPage,
    errorMessage,
    isDetailRefreshing,
    isRefreshing,
    loadAudits,
    pageSize: PAGE_SIZE,
    selectAudit,
    selectedAudit,
  }
})

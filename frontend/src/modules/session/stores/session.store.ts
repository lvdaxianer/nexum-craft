import { computed, markRaw, shallowRef } from 'vue'
import { defineStore } from 'pinia'
import {
  DEFAULT_SESSION_PAGE,
  DEFAULT_SESSION_PAGE_SIZE,
  listSessionsRequest,
  syncPersonalSkillsRequest,
  type QuickSessionListQuery,
  type QuickSessionPage,
  type QuickSessionRecord,
} from '../quick-session-api'
import { createSessionActions } from './session-actions'
import { useSessionTagStore } from './session-tag.store'
import { useMarketplaceStore } from '@/modules/marketplace/stores/marketplace.store'
import { translate } from '@/i18n'

export interface SessionListState extends QuickSessionPage {
  loading: boolean
  error: string
}

export interface PersonalSkillSyncState {
  status: 'idle' | 'pending' | 'success' | 'error'
  fingerprint: string
  skillVersion: number
  error: string
}

const emptyPage: QuickSessionPage = {
  items: [],
  page: DEFAULT_SESSION_PAGE,
  pageSize: DEFAULT_SESSION_PAGE_SIZE,
  total: 0,
  totalPages: 0,
  hasNext: false,
}

export const useSessionStore = defineStore('quick-session', () => {
  const listState = shallowRef<SessionListState>({ ...emptyPage, loading: false, error: '' })
  const pendingActions = shallowRef<Record<string, boolean>>({})
  const activeQuery = shallowRef<QuickSessionListQuery>({ page: DEFAULT_SESSION_PAGE, pageSize: DEFAULT_SESSION_PAGE_SIZE, status: 'ACTIVE' })
  const tagStore = useSessionTagStore()
  const personalSkillSync = shallowRef<Record<string, PersonalSkillSyncState>>({})
  const personalSkillSyncPromises = new Map<string, Promise<boolean>>()
  let listRequestSerial = 0

  function reset() {
    listRequestSerial += 1
    listState.value = { ...emptyPage, loading: false, error: '' }
    activeQuery.value = { page: DEFAULT_SESSION_PAGE, pageSize: DEFAULT_SESSION_PAGE_SIZE, status: 'ACTIVE' }
    pendingActions.value = {}
    personalSkillSync.value = {}
    personalSkillSyncPromises.clear()
    tagStore.reset()
  }

  const items = computed(() => listState.value.items)
  const loading = computed(() => listState.value.loading)
  const errorMessage = computed(() => listState.value.error)
  const tags = computed(() => tagStore.tags)
  const tagError = computed(() => tagStore.tagError)
  const tagLoading = computed(() => tagStore.tagLoading)

  function personalSkillSyncStateFor(id: string): PersonalSkillSyncState {
    return personalSkillSync.value[id] ?? { status: 'idle', fingerprint: '', skillVersion: 0, error: '' }
  }

  async function syncPersonalSkills(sessionId: string): Promise<boolean> {
    const marketplaceStore = useMarketplaceStore()
    const existingState = personalSkillSyncStateFor(sessionId)
    if (marketplaceStore.personalSyncState === 'synced'
      && marketplaceStore.personalSkillVersion > 0
      && existingState.status === 'success'
      && existingState.skillVersion === marketplaceStore.personalSkillVersion) {
      return true
    }
    const existing = personalSkillSyncPromises.get(sessionId)
    if (existing) return existing
    const promise = syncPersonalSkillsRequest(sessionId)
      .then((result) => {
        personalSkillSync.value = {
          ...personalSkillSync.value,
          [sessionId]: {
            status: 'success', fingerprint: result.fingerprint, skillVersion: result.skillVersion, error: '',
          },
        }
        marketplaceStore.markPersonalSkillsSynced(result.skillVersion)
        listState.value = {
          ...listState.value,
          items: listState.value.items.map((item) => item.id === sessionId
            ? { ...item, personalSkillVersion: result.skillVersion }
            : item),
        }
        return true
      })
      .catch((error) => {
        personalSkillSync.value = {
          ...personalSkillSync.value,
          [sessionId]: {
            status: 'error', fingerprint: '', skillVersion: 0,
            error: error instanceof Error ? error.message : translate('session.personalSkillSyncFailed'),
          },
        }
        return false
      })
      .finally(() => personalSkillSyncPromises.delete(sessionId))
    personalSkillSync.value = {
      ...personalSkillSync.value,
      [sessionId]: { status: 'pending', fingerprint: '', skillVersion: 0, error: '' },
    }
    personalSkillSyncPromises.set(sessionId, promise)
    return promise
  }

  /**
   * 按会话标识和字段内容复用未变化的行对象。
   * @param current 当前列表
   * @param incoming 服务端列表
   * @return 合并后的列表
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function mergeSessionItems(current: QuickSessionRecord[], incoming: QuickSessionRecord[]): QuickSessionRecord[] {
    const currentById = new Map(current.map((item) => [item.id, item]))
    return incoming.map((item) => {
      const previous = currentById.get(item.id)
      return previous && isSameSession(previous, item) ? previous : markRaw(item)
    })
  }

  /**
   * 比较会话的展示字段和标签字段。
   * @param previous 旧会话
   * @param next 新会话
   * @return 是否没有可见变化
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function isSameSession(previous: QuickSessionRecord, next: QuickSessionRecord): boolean {
    const sameTags = previous.tags.length === next.tags.length
      && previous.tags.every((tag, index) => tag.id === next.tags[index]?.id
        && tag.name === next.tags[index]?.name && tag.color === next.tags[index]?.color)
    return sameTags && previous.title === next.title
      && previous.titleSource === next.titleSource && previous.status === next.status
      && previous.workspaceId === next.workspaceId && previous.forkedFromId === next.forkedFromId
      && previous.lastMessageAt === next.lastMessageAt && previous.updatedAt === next.updatedAt
      && previous.messageSummary === next.messageSummary
      && previous.personalSkillVersion === next.personalSkillVersion
  }

  /**
   * 按稳定 ID 合并列表并忽略过期请求结果。
   * @param query 列表筛选和分页参数
   * @return 请求是否成为当前列表结果
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function loadSessions(query: QuickSessionListQuery = {}): Promise<boolean> {
    const requestId = ++listRequestSerial
    const nextQuery = { ...activeQuery.value, ...query, page: query.page ?? DEFAULT_SESSION_PAGE }
    activeQuery.value = nextQuery
    listState.value = { ...listState.value, loading: true, error: '' }
    try {
      const page = await listSessionsRequest(nextQuery)
      if (requestId !== listRequestSerial) return false
      commitSessionPage(page)
      return true
    } catch (error) {
      if (requestId !== listRequestSerial) return false
      setSessionListError(error)
      return false
    }
  }

  /**
   * 提交当前请求返回的会话页。
   * @param page 会话分页结果
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function commitSessionPage(page: QuickSessionPage): void {
    listState.value = { ...page, items: mergeSessionItems(listState.value.items, page.items), loading: false, error: '' }
  }

  /**
   * 保留旧列表并记录可重试的加载错误。
   * @param error 请求异常
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function setSessionListError(error: unknown): void {
    listState.value = {
      ...listState.value,
      loading: false,
      error: error instanceof Error ? error.message : translate('sn.listLoadFailed2'),
    }
  }

  /**
   * 从当前分页结果读取会话。
   * @param id 会话标识
   * @return 会话或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function getSessionById(id: string): QuickSessionRecord | undefined {
    return listState.value.items.find((item) => item.id === id)
  }

  const sessionActions = createSessionActions({ listState, activeQuery, pendingActions, tagStore })

  return {
    ...sessionActions,
    activeQuery,
    createTag: tagStore.createTag,
    errorMessage,
    getSessionById,
    items,
    listState,
    loadSessions,
    loadTags: tagStore.loadTags,
    loading,
    pendingActions,
    personalSkillSync,
    personalSkillSyncStateFor,
    reset,
    syncPersonalSkills,
    tags,
    tagError,
    tagLoading,
  }
})

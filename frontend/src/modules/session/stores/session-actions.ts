import { markRaw, type ShallowRef } from 'vue'
import {
  archiveQuickSessionRequest,
  attachSessionTagRequest,
  batchArchiveQuickSessionsRequest,
  batchDeleteQuickSessionsRequest,
  createQuickSessionRequest,
  deleteQuickSessionRequest,
  detachSessionTagRequest,
  forkQuickSessionRequest,
  renameQuickSessionRequest,
  restoreQuickSessionRequest,
  type QuickSessionCreateInput,
  type BatchSessionActionResult,
  type QuickSessionRecord,
  type SessionTagInput,
  type SessionTagRecord,
} from '../quick-session-api'
import type { QuickSessionListQuery } from '../quick-session-api'
import type { SessionListState } from './session.store'
import { translate } from '@/i18n'

interface SessionTagActions {
  getTagById(id: string): SessionTagRecord | undefined
  updateTag(id: string, input: SessionTagInput): Promise<SessionTagRecord>
  deleteTag(id: string): Promise<void>
}

interface SessionActionOptions {
  listState: ShallowRef<SessionListState>
  activeQuery: ShallowRef<QuickSessionListQuery>
  pendingActions: ShallowRef<Record<string, boolean>>
  tagStore: SessionTagActions
}

/**
 * 创建快速会话的状态变更动作。
 * @param options 会话列表和标签状态引用
 * @return 会话状态变更动作集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function createSessionActions(options: SessionActionOptions) {
  const { listState, activeQuery, pendingActions, tagStore } = options

  /**
   * 设置指定会话的操作中状态。
   * @param id 会话标识
   * @param pending 是否正在请求
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function setPending(id: string, pending: boolean): void {
    const next = { ...pendingActions.value }
    if (pending) next[id] = true
    else delete next[id]
    pendingActions.value = next
  }

  /**
   * 读取当前列表中的会话。
   * @param id 会话标识
   * @return 会话或 undefined
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function findSession(id: string): QuickSessionRecord | undefined {
    return listState.value.items.find((item) => item.id === id)
  }

  /**
   * 替换当前列表中的一个会话。
   * @param updated 服务端会话
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function replaceSession(updated: QuickSessionRecord): void {
    listState.value = {
      ...listState.value,
      items: listState.value.items.map((item) => item.id === updated.id ? markRaw(updated) : item),
    }
  }

  /**
   * 从当前列表中移除一个会话。
   * @param id 会话标识
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  function removeSession(id: string): void {
    listState.value = { ...listState.value, items: listState.value.items.filter((item) => item.id !== id) }
  }

  /**
   * 创建会话并加入当前列表顶部。
   * @param input 临时工作区和会话输入
   * @return 新建会话
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function createSession(input: QuickSessionCreateInput = {}): Promise<QuickSessionRecord> {
    const session = await createQuickSessionRequest(input)
    listState.value = { ...listState.value, items: [markRaw(session), ...listState.value.items], total: listState.value.total + 1 }
    return session
  }

  /**
   * 更新会话标题并保持列表稳定。
   * @param id 会话标识
   * @param title 新标题
   * @return 更新后的会话
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function renameSession(id: string, title: string): Promise<QuickSessionRecord> {
    return runSessionAction(id, () => renameQuickSessionRequest(id, title), replaceSession)
  }

  /**
   * 归档会话并从活动列表移除。
   * @param id 会话标识
   * @return 归档后的会话
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function archiveSession(id: string): Promise<QuickSessionRecord> {
    return runSessionAction(id, archiveQuickSessionRequest, (updated) => {
      if (activeQuery.value.status === 'ACTIVE') removeSession(id)
      else replaceSession(updated)
    })
  }

  /**
   * 一次请求批量归档当前页活动会话，并只移除服务端确认成功的项目。
   *
   * @param ids 会话标识集合
   * @return 批量归档结果
   * @author lvdaxianer@yeah.net
   * @date 2026-12-31
   */
  async function batchArchiveSessions(ids: string[]): Promise<BatchSessionActionResult> {
    const result = await runBatchSessionAction('archive', ids, batchArchiveQuickSessionsRequest)
    commitBatchResult(result)
    return result
  }

  /**
   * 恢复会话并从归档列表移除。
   * @param id 会话标识
   * @return 恢复后的会话
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function restoreSession(id: string): Promise<QuickSessionRecord> {
    return runSessionAction(id, restoreQuickSessionRequest, (updated) => {
      if (activeQuery.value.status === 'ARCHIVED') removeSession(id)
      else replaceSession(updated)
    })
  }

  /**
   * 永久删除归档会话并在服务端成功后移除当前列表项。
   * @param id 会话标识
   * @return 删除完成
   * @author lvdaxianer@yeah.net
   * @date 2026-12-18
   */
  async function deleteSession(id: string): Promise<void> {
    if (pendingActions.value[id]) throw new Error(translate('sn.actionPending'))
    setPending(id, true)
    try {
      await deleteQuickSessionRequest(id)
      removeSession(id)
      listState.value = { ...listState.value, total: Math.max(0, listState.value.total - 1) }
    } finally {
      setPending(id, false)
    }
  }

  /**
   * 一次请求批量删除归档会话，并保留服务端返回的失败项目。
   *
   * @param ids 会话标识集合
   * @return 批量删除结果
   * @author lvdaxianer@yeah.net
   * @date 2026-12-31
   */
  async function batchDeleteSessions(ids: string[]): Promise<BatchSessionActionResult> {
    const result = await runBatchSessionAction('delete', ids, batchDeleteQuickSessionsRequest)
    commitBatchResult(result)
    return result
  }

  /**
   * 仅从当前列表移除服务端确认成功的会话。
   *
   * @param result 批量动作结果
   * @author lvdaxianer@yeah.net
   * @date 2026-12-31
   */
  function commitBatchResult(result: BatchSessionActionResult): void {
    const successIds = new Set(result.successIds)
    const removedCount = listState.value.items.filter((item) => successIds.has(item.id)).length
    listState.value = {
      ...listState.value,
      items: listState.value.items.filter((item) => !successIds.has(item.id)),
      total: Math.max(0, listState.value.total - removedCount),
    }
  }

  /**
   * 执行带重复提交保护的批量会话请求。
   *
   * @param action 批量动作类型
   * @param ids 会话标识集合
   * @param request 批量请求函数
   * @return 批量动作结果
   * @author lvdaxianer@yeah.net
   * @date 2026-12-31
   */
  async function runBatchSessionAction(
    action: 'archive' | 'delete',
    ids: string[],
    request: (sessionIds: string[]) => Promise<BatchSessionActionResult>,
  ): Promise<BatchSessionActionResult> {
    const actionId = `batch:${action}`
    if (pendingActions.value[actionId]) throw new Error(translate('sn.actionPending'))
    setPending(actionId, true)
    try {
      return await request(ids)
    } finally {
      setPending(actionId, false)
    }
  }

  /**
   * Fork 会话并增量加入活动列表。
   * @param id 源会话标识
   * @return Fork 后的新会话
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function forkSession(id: string): Promise<QuickSessionRecord> {
    return runSessionAction(id, forkQuickSessionRequest, (forked) => {
      if (activeQuery.value.status === 'ACTIVE') {
        listState.value = { ...listState.value, items: [markRaw(forked), ...listState.value.items], total: listState.value.total + 1 }
      }
    })
  }

  /**
   * 更新标签并同步当前列表中的标签引用。
   * @param id 标签标识
   * @param input 标签资料
   * @return 更新后的标签
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function updateTag(id: string, input: SessionTagInput): Promise<SessionTagRecord> {
    const tag = await tagStore.updateTag(id, input)
    listState.value = {
      ...listState.value,
      items: listState.value.items.map((session) => session.tags.some((item) => item.id === tag.id)
        ? markRaw({ ...session, tags: session.tags.map((item) => item.id === tag.id ? tag : item) })
        : session),
    }
    return tag
  }

  /**
   * 删除标签并解除当前列表中的关联。
   * @param id 标签标识
   * @return 删除完成
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function deleteTag(id: string): Promise<void> {
    await tagStore.deleteTag(id)
    listState.value = {
      ...listState.value,
      items: listState.value.items.map((session) => session.tags.some((tag) => tag.id === id)
        ? markRaw({ ...session, tags: session.tags.filter((tag) => tag.id !== id) })
        : session),
    }
  }

  /**
   * 绑定标签并更新会话标签集合。
   * @param sessionId 会话标识
   * @param tagId 标签标识
   * @return 绑定完成
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function attachTag(sessionId: string, tagId: string): Promise<void> {
    await runTagAction(sessionId, tagId, () => attachSessionTagRequest(sessionId, tagId), () => {
      const tag = tagStore.getTagById(tagId)
      const session = findSession(sessionId)
      if (tag && session && !session.tags.some((item) => item.id === tagId)) replaceSession({ ...session, tags: [...session.tags, tag] })
    })
  }

  /**
   * 解除标签并更新会话标签集合。
   * @param sessionId 会话标识
   * @param tagId 标签标识
   * @return 解除完成
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function detachTag(sessionId: string, tagId: string): Promise<void> {
    await runTagAction(sessionId, tagId, () => detachSessionTagRequest(sessionId, tagId), () => {
      const session = findSession(sessionId)
      if (session) replaceSession({ ...session, tags: session.tags.filter((tag) => tag.id !== tagId) })
    })
  }

  /**
   * 执行一个带防重复状态的会话标签动作。
   * @param sessionId 会话标识
   * @param tagId 标签标识
   * @param request 远程请求
   * @param commit 成功后的本地更新
   * @return 无返回值
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function runTagAction(
    sessionId: string,
    tagId: string,
    request: () => Promise<void>,
    commit: () => void,
  ): Promise<void> {
    const actionId = `${sessionId}:tag:${tagId}`
    if (pendingActions.value[actionId]) throw new Error(translate('sn.tagPending'))
    setPending(actionId, true)
    try {
      await request()
      commit()
    } finally {
      setPending(actionId, false)
    }
  }

  /**
   * 执行一个带防重复状态的会话动作。
   * @param id 会话标识
   * @param request 远程请求
   * @param commit 成功后的本地合并动作
   * @return 服务端会话
   * @author lvdaxianer@yeah.net
   * @date 2026-12-15
   */
  async function runSessionAction(
    id: string,
    request: (id: string) => Promise<QuickSessionRecord>,
    commit: (session: QuickSessionRecord) => void,
  ): Promise<QuickSessionRecord> {
    if (pendingActions.value[id]) throw new Error(translate('sn.actionPending'))
    setPending(id, true)
    try {
      const session = await request(id)
      commit(session)
      return session
    } finally {
      setPending(id, false)
    }
  }

  return {
    archiveSession,
    attachTag,
    batchArchiveSessions,
    batchDeleteSessions,
    createSession,
    deleteSession,
    deleteTag,
    detachTag,
    forkSession,
    renameSession,
    restoreSession,
    updateTag,
  }
}

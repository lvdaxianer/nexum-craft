import { apiClient } from '@/api'

export const DEFAULT_SESSION_PAGE = 1
export const DEFAULT_SESSION_PAGE_SIZE = 20
export const MAX_SESSION_PAGE_SIZE = 100
export const SESSION_CREATE_TIMEOUT_MS = 60_000

export type QuickSessionStatus = 'ACTIVE' | 'ARCHIVED'
export type QuickSessionWorkspaceType = 'git' | 'folder' | 'blank'

export interface SessionTagRecord {
  id: string
  name: string
  color: string
}

export interface QuickSessionRecord {
  id: string
  title: string
  titleSource: 'DEFAULT' | 'AUTO' | 'MANUAL' | string
  status: QuickSessionStatus | string
  workspaceId: string
  forkedFromId: string | null
  lastMessageAt: string | null
  updatedAt: string
  messageSummary: string
  tags: SessionTagRecord[]
  personalSkillVersion?: number | null
}

export interface QuickSessionListQuery {
  page?: number
  pageSize?: number
  query?: string
  tagId?: string
  status?: QuickSessionStatus
  sort?: 'updatedAt' | 'createdAt' | 'lastMessageAt'
}

export interface QuickSessionPage {
  items: QuickSessionRecord[]
  page: number
  pageSize: number
  total: number
  totalPages: number
  hasNext: boolean
}

export interface PersonalSkillSyncResult {
  sessionId: string
  fingerprint: string
  changed: boolean
  skillVersion: number
}

/**
 * 批量动作中的单项失败结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export interface BatchSessionActionFailure {
  id: string
  errorCode: string
  message: string
}

/**
 * 批量动作的服务端结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export interface BatchSessionActionResult {
  action: 'ARCHIVE' | 'DELETE'
  requestedCount: number
  successIds: string[]
  failed: BatchSessionActionFailure[]
}

/**
 * 批量动作请求体。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export interface BatchSessionActionInput {
  sessionIds: string[]
}

export interface QuickSessionCreateInput {
  name?: string
  type?: QuickSessionWorkspaceType
  branch?: string
  sessionPrompt?: string
  idempotencyKey?: string
}

export interface SessionTagInput {
  name: string
  color: string
}

interface BackendQuickSessionPage {
  items: BackendQuickSessionCardRecord[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  hasNext: boolean
}

interface BackendBatchSessionActionResult {
  action: 'ARCHIVE' | 'DELETE'
  requestedCount: number
  successIds: string[]
  failed: BatchSessionActionFailure[]
}

type BackendQuickSessionRecord = Omit<QuickSessionRecord, 'id' | 'workspaceId' | 'forkedFromId' | 'tags'> & {
  id: string
  workspaceId: string
  forkedFromId?: string | null
  tags?: SessionTagRecord[]
  personalSkillVersion?: number | null
}

type BackendQuickSessionCardRecord = Omit<BackendQuickSessionRecord, 'messageSummary'>

/**
 * 将后端会话记录转换为前端稳定结构。
 * @param session 后端会话记录
 * @return 前端会话记录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function normalizeSession(session: BackendQuickSessionRecord): QuickSessionRecord {
  return {
    ...session,
    id: String(session.id),
    workspaceId: String(session.workspaceId),
    forkedFromId: session.forkedFromId ? String(session.forkedFromId) : null,
    tags: session.tags ?? [],
    personalSkillVersion: session.personalSkillVersion == null ? null : Number(session.personalSkillVersion),
  }
}

/**
 * 将后端分页结构转换为前端的一基页码结构。
 * @param page 后端分页结果
 * @return 前端分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function normalizePage(page: BackendQuickSessionPage): QuickSessionPage {
  return {
    items: page.items.map((session) => normalizeSession({ ...session, messageSummary: '' })),
    page: page.page + 1,
    pageSize: page.size,
    total: page.totalElements,
    totalPages: page.totalPages,
    hasNext: page.hasNext,
  }
}

/**
 * 创建请求幂等键。
 * @param prefix 幂等键前缀
 * @return 幂等键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
function createIdempotencyKey(prefix: string): string {
  return typeof globalThis.crypto?.randomUUID === 'function'
    ? globalThis.crypto.randomUUID()
    : `${prefix}-${Date.now()}`
}

/**
 * 获取快速会话分页列表。
 * @param query 会话筛选和分页参数
 * @return 会话分页结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function listSessionsRequest(query: QuickSessionListQuery = {}): Promise<QuickSessionPage> {
  const page = Math.max(DEFAULT_SESSION_PAGE, query.page ?? DEFAULT_SESSION_PAGE)
  const pageSize = Math.min(MAX_SESSION_PAGE_SIZE, Math.max(DEFAULT_SESSION_PAGE, query.pageSize ?? DEFAULT_SESSION_PAGE_SIZE))
  return apiClient.get<BackendQuickSessionPage>('/sessions', {
    query: {
      q: query.query?.trim() || undefined,
      tagId: query.tagId || undefined,
      status: query.status ?? 'ACTIVE',
      page: page - 1,
      size: pageSize,
      sort: query.sort ?? 'updatedAt',
      direction: 'desc',
    },
    skipGlobalLoading: true,
  }).then(normalizePage)
}

/**
 * 创建快速会话并把幂等键放入请求头。
 * @param input 临时工作区和会话输入
 * @return 新建会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function createQuickSessionRequest(input: QuickSessionCreateInput = {}): Promise<QuickSessionRecord> {
  const { idempotencyKey = createIdempotencyKey('quick-session'), ...body } = input
  return apiClient.post<BackendQuickSessionRecord, QuickSessionCreateInput>('/sessions', body, {
    headers: { 'Idempotency-Key': idempotencyKey },
    timeoutMs: SESSION_CREATE_TIMEOUT_MS,
  }).then(normalizeSession)
}

/**
 * 获取快速会话详情。
 * @param sessionId 会话标识
 * @return 会话详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function getQuickSessionRequest(sessionId: string): Promise<QuickSessionRecord> {
  return apiClient.get<BackendQuickSessionRecord>(`/sessions/${encodeURIComponent(sessionId)}`, {
    skipGlobalLoading: true,
  }).then(normalizeSession)
}

/**
 * 手动更新快速会话标题。
 * @param sessionId 会话标识
 * @param title 新标题
 * @return 更新后的会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function renameQuickSessionRequest(sessionId: string, title: string): Promise<QuickSessionRecord> {
  return apiClient.patch<BackendQuickSessionRecord, { title: string }>(`/sessions/${encodeURIComponent(sessionId)}`, { title }).then(normalizeSession)
}

/**
 * 归档快速会话。
 * @param sessionId 会话标识
 * @return 归档后的会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function archiveQuickSessionRequest(sessionId: string): Promise<QuickSessionRecord> {
  return apiClient.post<BackendQuickSessionRecord>(`/sessions/${encodeURIComponent(sessionId)}/archive`).then(normalizeSession)
}

/**
 * 恢复快速会话。
 * @param sessionId 会话标识
 * @return 恢复后的会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function restoreQuickSessionRequest(sessionId: string): Promise<QuickSessionRecord> {
  return apiClient.post<BackendQuickSessionRecord>(`/sessions/${encodeURIComponent(sessionId)}/restore`).then(normalizeSession)
}

/**
 * 永久删除已归档快速会话及其工作区。
 * @param sessionId 会话标识
 * @return 删除完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function deleteQuickSessionRequest(sessionId: string): Promise<void> {
  return apiClient.delete<null>(`/sessions/${encodeURIComponent(sessionId)}`).then(() => undefined)
}

/**
 * 发送统一格式的批量会话动作请求并规范化响应。
 *
 * @param action 批量动作类型
 * @param sessionIds 会话标识集合
 * @return 批量动作结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
function batchSessionActionRequest(
  action: 'archive' | 'delete',
  sessionIds: string[],
): Promise<BatchSessionActionResult> {
  return apiClient.post<BackendBatchSessionActionResult, BatchSessionActionInput>(
    `/sessions/batch/${action}`,
    { sessionIds: [...new Set(sessionIds)] },
  ).then((result) => ({
    action: result.action,
    requestedCount: Number(result.requestedCount),
    successIds: result.successIds.map(String),
    failed: result.failed.map((failure) => ({
      id: String(failure.id),
      errorCode: String(failure.errorCode),
      message: String(failure.message),
    })),
  }))
}

/**
 * 一次请求批量归档活动会话。
 *
 * @param sessionIds 会话标识集合
 * @return 批量归档结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function batchArchiveQuickSessionsRequest(sessionIds: string[]): Promise<BatchSessionActionResult> {
  return batchSessionActionRequest('archive', sessionIds)
}

/**
 * 一次请求批量永久删除归档会话。
 *
 * @param sessionIds 会话标识集合
 * @return 批量删除结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function batchDeleteQuickSessionsRequest(sessionIds: string[]): Promise<BatchSessionActionResult> {
  return batchSessionActionRequest('delete', sessionIds)
}

/**
 * Fork 快速会话并复制完整上下文。
 * @param sessionId 源会话标识
 * @param idempotencyKey 幂等键
 * @return Fork 后的新会话
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function forkQuickSessionRequest(sessionId: string, idempotencyKey = createIdempotencyKey('quick-session-fork')): Promise<QuickSessionRecord> {
  return apiClient.post<BackendQuickSessionRecord>(`/sessions/${encodeURIComponent(sessionId)}/fork`, undefined, {
    headers: { 'Idempotency-Key': idempotencyKey },
  }).then(normalizeSession)
}

/** 在进入聊天前同步当前用户个人 Skill，并返回服务端版本指纹。 */
export function syncPersonalSkillsRequest(sessionId: string): Promise<PersonalSkillSyncResult> {
  return apiClient.post<{ sessionId: string; fingerprint: string; changed: boolean; skillVersion?: number }>(
    `/sessions/${encodeURIComponent(sessionId)}/personal-skills/sync`,
  ).then((result) => ({ ...result, sessionId: String(result.sessionId), skillVersion: Number(result.skillVersion ?? 1) }))
}

/**
 * 获取当前用户的会话标签。
 * @return 标签列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function listSessionTagsRequest(): Promise<SessionTagRecord[]> {
  return apiClient.get<SessionTagRecord[]>('/session-tags', { skipGlobalLoading: true })
}

/**
 * 创建会话标签。
 * @param input 标签资料
 * @return 新标签
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function createSessionTagRequest(input: SessionTagInput): Promise<SessionTagRecord> {
  return apiClient.post<SessionTagRecord, SessionTagInput>('/session-tags', input)
}

/**
 * 更新会话标签。
 * @param tagId 标签标识
 * @param input 标签资料
 * @return 更新后的标签
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function updateSessionTagRequest(tagId: string, input: SessionTagInput): Promise<SessionTagRecord> {
  return apiClient.patch<SessionTagRecord, SessionTagInput>(`/session-tags/${encodeURIComponent(tagId)}`, input)
}

/**
 * 删除会话标签。
 * @param tagId 标签标识
 * @return 删除完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function deleteSessionTagRequest(tagId: string): Promise<void> {
  return apiClient.delete<null>(`/session-tags/${encodeURIComponent(tagId)}`).then(() => undefined)
}

/**
 * 绑定会话标签。
 * @param sessionId 会话标识
 * @param tagId 标签标识
 * @return 绑定完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function attachSessionTagRequest(sessionId: string, tagId: string): Promise<void> {
  return apiClient.put<null>(`/session-tags/sessions/${encodeURIComponent(sessionId)}/tags/${encodeURIComponent(tagId)}`).then(() => undefined)
}

/**
 * 解除会话标签。
 * @param sessionId 会话标识
 * @param tagId 标签标识
 * @return 解除完成
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
export function detachSessionTagRequest(sessionId: string, tagId: string): Promise<void> {
  return apiClient.delete<null>(`/session-tags/sessions/${encodeURIComponent(sessionId)}/tags/${encodeURIComponent(tagId)}`).then(() => undefined)
}

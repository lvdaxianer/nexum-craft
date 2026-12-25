export type SourcePreparationStatus = 'PENDING' | 'PROCESSING' | 'READY' | 'FAILED'
import { translate } from '@/i18n'

export interface SourcePreparationRepository {
  source: string
  branch: string
  directoryName: string
  purpose?: string
  status?: SourcePreparationStatus
  errorCode?: string
  errorMessage?: string
  retryable?: boolean
}

export interface SourcePreparationInput {
  source?: string
  branch?: string
  repositories?: SourcePreparationRepository[]
}

const STORAGE_PREFIX = 'nexum.session.source-preparation.'

/**
 * 构造会话首次执行的 Git 来源准备消息。
 * @param input Git 来源或多仓库来源和状态
 * @returns 要发送给模型的消息；非 Git 来源返回空字符串
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function buildSourcePreparationMessage(input: SourcePreparationInput): string {
  if (Array.isArray(input.repositories)) {
    const actionable = actionableRepositories(input.repositories)
    if (actionable.length === 0) return ''
    const steps = actionable.map((repository, index) =>
      translate('sp.stepFull', { i: index + 1, source: repository.source, dir: repository.directoryName, branch: repository.branch }),
    ).join('\n')
    return translate('sp.instruction', { steps })
  }

  const source = input.source?.trim() ?? ''
  const branch = input.branch?.trim() ?? ''
  if (!source || !branch || branch === translate('ws.noGitBranch')) return ''
  return translate('sp.single', { source, branch })
}

/**
 * 暂存一次性来源准备上下文。
 * @param workspaceId 工作区标识
 * @param input Git 来源或多仓库来源和状态
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function saveSourcePreparation(workspaceId: string, input: SourcePreparationInput): void {
  if (typeof window === 'undefined') return
  window.sessionStorage.setItem(`${STORAGE_PREFIX}${workspaceId}`, JSON.stringify(input))
}

/**
 * 读取一次性来源准备上下文。
 * @param workspaceId 工作区标识
 * @returns 已暂存上下文或 null
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function readSourcePreparation(workspaceId: string): SourcePreparationInput | null {
  if (typeof window === 'undefined') return null
  const raw = window.sessionStorage.getItem(`${STORAGE_PREFIX}${workspaceId}`)
  if (!raw) return null
  try {
    const value = JSON.parse(raw) as Partial<SourcePreparationInput>
    if (Array.isArray(value.repositories)) {
      return { repositories: value.repositories.filter(isRepository) }
    }
    return typeof value.source === 'string' && typeof value.branch === 'string'
      ? { source: value.source, branch: value.branch }
      : null
  } catch {
    return null
  }
}

/**
 * 用服务端 SessionBinding 的仓库上下文初始化一次性 AI 准备任务。
 * 已有任务可能来自项目设置或工作区克隆，不会被覆盖。
 *
 * @param workspaceId 工作区标识
 * @param repositories 会话绑定中的仓库上下文
 * @returns 是否创建了新的本地任务
 */
export function ensureSourcePreparation(
  workspaceId: string,
  repositories: SourcePreparationRepository[],
): boolean {
  if (readSourcePreparation(workspaceId) || !repositories.length) return false
  const valid = repositories.filter((repository) => normalizeRepository(repository) !== null)
  if (!valid.length) return false
  saveSourcePreparation(workspaceId, { repositories: valid })
  return true
}

/**
 * 清除一次性来源准备上下文。
 * @param workspaceId 工作区标识
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function clearSourcePreparation(workspaceId: string): void {
  if (typeof window !== 'undefined') window.sessionStorage.removeItem(`${STORAGE_PREFIX}${workspaceId}`)
}

/**
 * 发送并消费一次性来源准备上下文。
 * @param workspaceId 工作区标识
 * @param sessionId 会话标识
 * @param sendMessage 会话消息发送函数
 * @returns 是否发送了来源准备消息
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export async function sendStoredSourcePreparation(
  workspaceId: string,
  sessionId: string,
  sendMessage: (input: { sessionID: string; text: string }) => Promise<unknown>,
): Promise<boolean> {
  const pending = readSourcePreparation(workspaceId)
  const message = pending ? buildSourcePreparationMessage(pending) : ''
  if (!message) {
    if (pending && (!Array.isArray(pending.repositories)
      || pending.repositories.every((repository) => repository.status === 'READY'))) {
      clearSourcePreparation(workspaceId)
    }
    return false
  }
  await sendMessage({ sessionID: sessionId, text: message })
  if (Array.isArray(pending?.repositories)) {
    const actionable = new Set(actionableRepositories(pending.repositories).map((repository) => repository.directoryName))
    saveSourcePreparation(workspaceId, {
      repositories: pending.repositories.map((repository) => actionable.has(repository.directoryName)
        ? { ...repository, status: 'PROCESSING' }
        : repository),
    })
  } else {
    clearSourcePreparation(workspaceId)
  }
  return true
}

/**
 * 更新单个仓库的来源准备结果，并保留其它仓库状态。
 * @param workspaceId 工作区标识
 * @param directoryName 仓库目标目录名
 * @param patch 仓库结果状态
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function updateSourcePreparationStatus(
  workspaceId: string,
  directoryName: string,
  patch: Pick<SourcePreparationRepository, 'status' | 'errorCode' | 'errorMessage' | 'retryable'>,
): void {
  const pending = readSourcePreparation(workspaceId)
  if (!pending?.repositories) return
  const repositories = pending.repositories.map((repository) => repository.directoryName === directoryName
    ? { ...repository, ...patch }
    : repository)
  if (repositories.length > 0 && repositories.every((repository) => repository.status === 'READY')) {
    clearSourcePreparation(workspaceId)
    return
  }
  saveSourcePreparation(workspaceId, { repositories })
}

/**
 * 重试当前来源准备上下文中的失败仓库。
 * @param workspaceId 工作区标识
 * @param sessionId 会话标识
 * @param sendMessage 会话消息发送函数
 * @returns 是否发送了失败仓库重试消息
 * @author lvdaxianer@yeah.net
 * @date 2026-12-18
 */
export function retryFailedSourcePreparation(
  workspaceId: string,
  sessionId: string,
  sendMessage: (input: { sessionID: string; text: string }) => Promise<unknown>,
): Promise<boolean> {
  return sendStoredSourcePreparation(workspaceId, sessionId, sendMessage)
}

function actionableRepositories(values: SourcePreparationRepository[]): SourcePreparationRepository[] {
  const repositories = values
    .map(normalizeRepository)
    .filter((repository): repository is SourcePreparationRepository => repository !== null)
  const hasStatus = repositories.some((repository) => repository.status)
  return repositories.filter((repository) => {
    if (!hasStatus) return true
    if (repository.status === 'FAILED') return repository.retryable !== false
    return repository.status === 'PENDING'
  })
}

function normalizeRepository(value: SourcePreparationRepository): SourcePreparationRepository | null {
  const source = value.source?.trim() ?? ''
  const branch = value.branch?.trim() ?? ''
  const directoryName = value.directoryName?.trim() ?? ''
  if (!source || !branch || branch === translate('ws.noGitBranch') || !isSafeDirectoryName(directoryName)) return null
  return { ...value, source, branch, directoryName }
}

function isRepository(value: unknown): value is SourcePreparationRepository {
  if (!value || typeof value !== 'object') return false
  const repository = value as Partial<SourcePreparationRepository>
  return typeof repository.source === 'string'
    && typeof repository.branch === 'string'
    && typeof repository.directoryName === 'string'
}

function isSafeDirectoryName(value: string): boolean {
  return Boolean(value)
    && value !== '.'
    && value !== '..'
    && !value.includes('/')
    && !value.includes('\\')
    && !/[\u0000-\u001f]/.test(value)
}

export interface SourcePreparationInput {
  source: string
  branch: string
}

const STORAGE_PREFIX = 'nexum.session.source-preparation.'

/**
 * 构造会话首次执行的 Git 来源准备消息。
 * @param input Git 来源和目标分支
 * @returns 要发送给模型的消息；非 Git 来源返回空字符串
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
export function buildSourcePreparationMessage(input: SourcePreparationInput): string {
  const source = input.source.trim()
  const branch = input.branch.trim()
  if (!source || !branch || branch === '无 Git 分支') return ''
  return `请将 Git 仓库 ${source} 克隆到当前工作区，并切换到 ${branch} 分支。完成后报告执行结果。`
}

/**
 * 暂存一次性来源准备上下文。
 * @param workspaceId 工作区标识
 * @param input Git 来源和目标分支
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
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
 * @date 2026-12-13
 */
export function readSourcePreparation(workspaceId: string): SourcePreparationInput | null {
  if (typeof window === 'undefined') return null
  const raw = window.sessionStorage.getItem(`${STORAGE_PREFIX}${workspaceId}`)
  if (!raw) return null
  try {
    const value = JSON.parse(raw) as Partial<SourcePreparationInput>
    return typeof value.source === 'string' && typeof value.branch === 'string'
      ? { source: value.source, branch: value.branch }
      : null
  } catch {
    return null
  }
}

/**
 * 清除一次性来源准备上下文。
 * @param workspaceId 工作区标识
 * @returns void
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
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
 * @date 2026-12-13
 */
export async function sendStoredSourcePreparation(
  workspaceId: string,
  sessionId: string,
  sendMessage: (input: { sessionID: string; text: string }) => Promise<unknown>,
): Promise<boolean> {
  const pending = readSourcePreparation(workspaceId)
  const message = pending ? buildSourcePreparationMessage(pending) : ''
  if (!message) {
    if (pending) clearSourcePreparation(workspaceId)
    return false
  }
  await sendMessage({ sessionID: sessionId, text: message })
  clearSourcePreparation(workspaceId)
  return true
}

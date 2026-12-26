import {
  type ModelPort,
  type ModelPrompt,
  type ModelMessage,
  type NexumGoal,
  type NexumGoalVerificationResult,
  type NexumGoalVerifier,
  type NexumModelConfigStore,
} from "nexum-ai/core"
import {
  createNexumConfiguredModelPort,
  createNexumIntegrationProtocolRegistry,
} from "nexum-ai/integrations"

const DEFAULT_TIMEOUT_MS = 60_000
const MAX_TRANSCRIPT_MESSAGES = 24
const MAX_MESSAGE_CHARS = 1_500
const MAX_SUMMARY_CHARS = 1_000
const MAX_EVIDENCE_COUNT = 20
const MAX_EVIDENCE_CHARS = 500
const VERDICT_STATUSES = ["passed", "incomplete", "failed"] as const

const VERIFIER_SYSTEM_PROMPT = [
  "你是严格的目标完成验收器，只根据给出的目标和执行证据判断是否完成。",
  "不要因为模型自称完成就判定通过；必须看到目标或成功条件已被实际执行证据支撑。",
  "只输出一个 JSON 对象，不要输出其他文字：",
  '{"status":"passed"|"incomplete"|"failed","summary":"简短结论","evidence":["证据"],"recoverable":false}',
  "passed 表示成功条件已满足；incomplete 表示仍有可推进的剩余工作；failed 表示目标明确不可达。",
].join("\n")

export type DeliveryGoalVerifierOptions = {
  readonly modelConfig: NexumModelConfigStore
  readonly modelPort?: ModelPort
  readonly timeoutMs?: number
}

type GoalVerificationInput = Parameters<NexumGoalVerifier["verify"]>[0]

/**
 * 创建交付运行时的模型 Goal 验收器。
 *
 * 默认每次验收按当前默认模型配置解析模型端口，兼容 Spring 启动后的模型同步；
 * 解析失败或临时调用异常返回有界恢复结果，调用方取消则原样抛出。
 *
 * @param options 验收器模型配置、可选端口覆盖与超时时间
 * @returns Nexum Goal 验收器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function createDeliveryGoalVerifier(options: DeliveryGoalVerifierOptions): NexumGoalVerifier {
  const model = options.modelPort ?? createNexumConfiguredModelPort({
    config: options.modelConfig,
    registry: createNexumIntegrationProtocolRegistry(),
  })
  const timeoutMs = normalizeTimeoutMs(options.timeoutMs)
  return {
    verify: (input) => verifyWithTimeout(model, timeoutMs, input),
  }
}

/**
 * 在超时与外部取消边界内执行一次模型验收。
 *
 * @param model 模型端口
 * @param timeoutMs 超时毫秒数
 * @param input Goal 验收上下文
 * @returns 验收结论
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function verifyWithTimeout(
  model: ModelPort,
  timeoutMs: number,
  input: GoalVerificationInput,
): Promise<NexumGoalVerificationResult> {
  // 已取消的请求直接抛出取消原因，不进入恢复队列
  if (input.signal.aborted) throw input.signal.reason ?? new Error("Goal verification aborted")
  const controller = new AbortController()
  const abortFromCaller = () => controller.abort(input.signal.reason)
  input.signal.addEventListener("abort", abortFromCaller, { once: true })
  const timer = setTimeout(() => controller.abort(new Error("Goal verification timeout")), timeoutMs)
  try {
    return await runModelVerification(model, input, controller.signal)
  } catch (error) {
    // 只有外部信号取消才抛出；内部超时或模型异常走有界 incomplete 恢复
    if (input.signal.aborted) throw error
    return incompleteRecovery()
  } finally {
    clearTimeout(timer)
    input.signal.removeEventListener("abort", abortFromCaller)
  }
}

/**
 * 调用模型并解析其 JSON 验收结论。
 *
 * @param model 模型端口
 * @param input Goal 验收上下文
 * @param signal 组合后的取消信号
 * @returns 验收结论，解析失败时返回有界恢复结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function runModelVerification(
  model: ModelPort,
  input: GoalVerificationInput,
  signal: AbortSignal,
): Promise<NexumGoalVerificationResult> {
  const output = await readModelText(model, buildModelPrompt(input, signal))
  return parseVerifierOutput(output) ?? incompleteRecovery()
}

/**
 * 消费模型文本流并拼接完整输出。
 *
 * @param model 模型端口
 * @param prompt 模型请求参数
 * @returns 拼接后的文本输出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function readModelText(model: ModelPort, prompt: ModelPrompt): Promise<string> {
  let text = ""
  for await (const chunk of model.prompt(prompt)) {
    // 只汇总正文文本，忽略推理增量与工具调用块
    if (chunk.type === "text" && chunk.content) text += chunk.content
  }
  return text
}

/**
 * 构造无工具单次调用的验收模型请求。
 *
 * @param input Goal 验收上下文
 * @param signal 组合后的取消信号
 * @returns 模型 Prompt 参数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function buildModelPrompt(input: GoalVerificationInput, signal: AbortSignal): ModelPrompt {
  const userTask = `${formatGoalBrief(input.goal)}\n\n最近执行记录：\n${summarizeTranscript(input.messages)}`
  return {
    sessionID: input.sessionID,
    text: userTask,
    messages: [
      { role: "system", content: VERIFIER_SYSTEM_PROMPT },
      { role: "user", content: userTask },
    ],
    toolChoice: "none",
    signal,
  }
}

/**
 * 格式化目标描述、成功条件与当前进展文本。
 *
 * @param goal 待验收 Goal
 * @returns 目标摘要文本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function formatGoalBrief(goal: NexumGoal): string {
  const criteria = goal.successCriteria.length > 0
    ? goal.successCriteria.map((item, index) => `${index + 1}. ${item}`).join("\n")
    : "未显式列出，按目标描述与可验证证据判断"
  const lines = [`目标：${goal.objective}`, `成功条件：\n${criteria}`]
  // 存在历史验收或执行进展时附加供模型参考
  if (goal.progress?.trim()) lines.push(`当前进展：${goal.progress.trim().slice(0, MAX_SUMMARY_CHARS)}`)
  return lines.join("\n")
}

/**
 * 剔除系统消息并截取有界尾部执行记录。
 *
 * @param messages 原始执行消息
 * @returns 有界转录文本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function summarizeTranscript(messages: readonly ModelMessage[]): string {
  const transcript = messages
    .filter((message) => message.role !== "system")
    .slice(-MAX_TRANSCRIPT_MESSAGES)
    .map(formatTranscriptMessage)
    .join("\n")
  return transcript || "（暂无执行记录）"
}

/**
 * 格式化单条非系统消息并截断超长内容。
 *
 * @param message 模型消息
 * @returns 单行角色前缀文本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function formatTranscriptMessage(message: ModelMessage): string {
  const content = (message.content ?? "").replaceAll("\r", " ").slice(0, MAX_MESSAGE_CHARS)
  return `${message.role}: ${content}`
}

/**
 * 从模型原始输出提取 JSON 对象并校验结构。
 *
 * @param raw 模型原始文本输出
 * @returns 合法验收结论或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function parseVerifierOutput(raw: string): NexumGoalVerificationResult | undefined {
  const start = raw.indexOf("{")
  const end = raw.lastIndexOf("}")
  // 未找到成对花括号时直接判为不可解析
  if (start < 0 || end <= start) return undefined
  const parsed = parseJsonRecord(raw.slice(start, end + 1))
  return parsed ? normalizeVerdict(parsed) : undefined
}

/**
 * 解析 JSON 文本并确认顶层为普通对象。
 *
 * @param jsonText JSON 字符串
 * @returns 键值对象或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function parseJsonRecord(jsonText: string): Record<string, unknown> | undefined {
  try {
    const value: unknown = JSON.parse(jsonText)
    return isRecord(value) ? value : undefined
  } catch (error) {
    // 仅容忍 JSON 语法错误，其余运行时异常向上抛出
    if (error instanceof SyntaxError) return undefined
    throw error
  }
}

/**
 * 校验状态枚举、摘要与证据字段并生成安全截断的验收结果。
 *
 * @param value 已解析 JSON 对象
 * @returns 类型安全的验收结论或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function normalizeVerdict(value: Record<string, unknown>): NexumGoalVerificationResult | undefined {
  const status = value.status
  const summary = typeof value.summary === "string" ? value.summary.trim() : ""
  // 状态枚举与摘要必须同时有效，否则视为解析失败
  if (!isVerdictStatus(status) || !summary) return undefined
  const evidence = normalizeEvidence(value.evidence)
  const base = { status, summary: summary.slice(0, MAX_SUMMARY_CHARS), ...(evidence ? { evidence } : {}) }
  // 显式 failed 仅在模型明确标记 recoverable 时允许恢复；incomplete 由上游自动延期
  if (status === "failed") return { ...base, recoverable: value.recoverable === true }
  return base
}

/**
 * 清洗证据字符串数组并限制条数与长度。
 *
 * @param value 原始证据字段
 * @returns 非空证据数组或 undefined
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function normalizeEvidence(value: unknown): readonly string[] | undefined {
  if (!Array.isArray(value)) return undefined
  const evidence = value
    .filter((item): item is string => typeof item === "string" && item.trim().length > 0)
    .slice(0, MAX_EVIDENCE_COUNT)
    .map((item) => item.trim().slice(0, MAX_EVIDENCE_CHARS))
  return evidence.length > 0 ? evidence : undefined
}

/**
 * 判断未知状态是否属于合法验收状态枚举。
 *
 * @param value 待检查值
 * @returns 属于合法状态时为 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isVerdictStatus(value: unknown): value is (typeof VERDICT_STATUSES)[number] {
  return typeof value === "string" && (VERDICT_STATUSES as readonly string[]).includes(value)
}

/**
 * 判断未知值是否为普通键值记录。
 *
 * @param value 待检查值
 * @returns 非数组对象时为 true
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value)
}

/**
 * 生成不泄露内部异常细节的有界恢复结果。
 *
 * @returns 可恢复的 incomplete 验收结论
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function incompleteRecovery(): NexumGoalVerificationResult {
  return {
    status: "incomplete",
    summary: "目标验收暂未得到可靠结论，将在有界恢复预算内继续核验。",
    recoverable: true,
  }
}

/**
 * 规范化验收超时时间。
 *
 * @param timeoutMs 外部传入超时毫秒数
 * @returns 正有限整数超时或默认超时
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function normalizeTimeoutMs(timeoutMs: number | undefined): number {
  if (timeoutMs !== undefined && Number.isFinite(timeoutMs) && timeoutMs > 0) return Math.floor(timeoutMs)
  return DEFAULT_TIMEOUT_MS
}

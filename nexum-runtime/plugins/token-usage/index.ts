import type { NexumPluginEntrypoint, NexumPluginHook } from "nexum-ai/application"
import type { NexumPluginHookEvent } from "nexum-ai/core"

const USAGE_EVENT = "run.usage"
const DEFAULT_TIMEOUT_MS = 5_000

export type TokenUsageHookOptions = {
  sinkUrl: string
  sinkToken: string
  fetch?: TokenUsageFetcher
  timeoutMs?: number
}

type TokenUsageFetcher = (input: RequestInfo | URL, init?: RequestInit) => Promise<Response>

/**
 * 创建 Token 用量 Hook，向平台内部接收端点发送受控事件。
 *
 * @param options - 接收端点和 HTTP 调用配置
 * @returns Session 作用域的 Token 用量 Hook
 * @throws {Error} 接收端点或共享密钥为空时抛出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
export function createTokenUsageHook(options: TokenUsageHookOptions): NexumPluginHook {
  const sinkUrl = requireText(options.sinkUrl, "NEXUM_USAGE_SINK_URL")
  const sinkToken = requireText(options.sinkToken, "NEXUM_USAGE_SINK_TOKEN")
  const request = options.fetch ?? globalThis.fetch
  const timeoutMs = options.timeoutMs ?? DEFAULT_TIMEOUT_MS
  return {
    id: "token-usage",
    events: [USAGE_EVENT],
    handle: (event) => sendUsageEvent(request, sinkUrl, sinkToken, timeoutMs, event),
  }
}

const tokenUsagePlugin: NexumPluginEntrypoint = {
  mount: async () => ({
    capabilities: ["token-usage-audit"],
    hooks: [
      createTokenUsageHook({
        sinkUrl: process.env.NEXUM_USAGE_SINK_URL ?? "",
        sinkToken: process.env.NEXUM_USAGE_SINK_TOKEN ?? "",
        timeoutMs: parseTimeout(process.env.NEXUM_USAGE_SINK_TIMEOUT_MS),
      }),
    ],
    unmount: async () => undefined,
  }),
}

/**
 * 将一次用量事件提交到平台内部接收端点。
 *
 * @param request - HTTP 请求函数
 * @param sinkUrl - 内部接收端点
 * @param sinkToken - 内部共享密钥
 * @param timeoutMs - 整体请求超时时间
 * @param event - Nexum Hook 事件
 * @returns 接收端点响应完成
 * @throws {Error} 接收端点返回非成功状态时抛出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
async function sendUsageEvent(
  request: TokenUsageFetcher,
  sinkUrl: string,
  sinkToken: string,
  timeoutMs: number,
  event: NexumPluginHookEvent,
): Promise<void> {
  const response = await request(sinkUrl, {
    method: "POST",
    headers: {
      Accept: "application/json",
      Authorization: `Bearer ${sinkToken}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(event),
    signal: AbortSignal.timeout(timeoutMs),
  })
  if (!response.ok) {
    throw new Error(`Token usage sink returned HTTP ${response.status}`)
  }
}

/**
 * 校验必填的非空文本配置。
 *
 * @param value - 待校验值
 * @param name - 配置名称
 * @returns 去除首尾空格后的配置值
 * @throws {Error} 配置为空时抛出
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
function requireText(value: string, name: string): string {
  const normalized = value.trim()
  if (!normalized) throw new Error(`${name} is required for token usage plugin`)
  return normalized
}

/**
 * 解析可选的正整数超时配置。
 *
 * @param value - 环境变量值
 * @returns 合法超时或默认值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
function parseTimeout(value: string | undefined): number {
  const parsed = Number(value)
  return Number.isInteger(parsed) && parsed > 0 ? parsed : DEFAULT_TIMEOUT_MS
}

export default tokenUsagePlugin

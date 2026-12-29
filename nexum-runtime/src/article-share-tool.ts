import type { NexumToolBinding, NexumToolResolver, ToolRequest } from "nexum-ai/core"
import { createHash } from "node:crypto"

export const PUBLISH_WORKSPACE_FILE_PREVIEW_TOOL_ID = "publish_workspace_file_preview"

type ArticleShareToolOptions = {
  platformBaseUrl: string
  authToken: string
  isExplicitlyRequested?: (sessionID: string) => boolean
  fetchImpl?: FetchLike
}

type FetchLike = (input: RequestInfo | URL, init?: RequestInit) => Promise<Response>

/** 创建发布工作区文件公开预览的懒加载 Tool Resolver。 */
export function createPublishWorkspaceFilePreviewToolResolver(
  options: ArticleShareToolOptions,
): NexumToolResolver {
  const baseUrl = normalizePlatformBaseUrl(options.platformBaseUrl)
  const authToken = requireText(options.authToken, "NEXUM_AUTH_TOKEN")
  const fetchImpl = options.fetchImpl ?? fetch
  const binding: NexumToolBinding = {
    definition: {
      name: PUBLISH_WORKSPACE_FILE_PREVIEW_TOOL_ID,
      description: "仅当用户明确要求分享、公开、生成链接或发给他人时，发布当前工作区内的文件并返回可复制的公开预览地址。调用前先使用文件工具确认目标存在。filePath 必须是当前会话工作区根目录下的相对文件路径，例如 artifacts/a.md；不得传入绝对路径、./ 前缀、_sessions/<sessionId>/ 前缀、路径穿越或目录路径。支持任意文件类型，但目标必须是工作区内的真实文件并满足平台大小与内容校验。普通写文件、预览、总结或任务完成不得调用。",
      parameters: {
        type: "object",
        properties: {
          filePath: { type: "string", description: "当前会话工作区根目录下的规范化相对文件路径。正确：artifacts/a.md、docs/manual.pdf；错误：/tmp/a.md、./artifacts/a.md、_sessions/<sessionId>/artifacts/a.md、artifacts/。只能传文件，不能传目录。" },
          title: { type: "string", description: "可选的公开文章标题。" },
        },
        required: ["filePath"],
        additionalProperties: false,
      },
    },
    execute: (request) => executePublish(request, baseUrl, authToken, fetchImpl),
  }
  return {
    resolverID: PUBLISH_WORKSPACE_FILE_PREVIEW_TOOL_ID,
    priority: 100,
    resolve: async (context) => {
      if (options.isExplicitlyRequested && !options.isExplicitlyRequested(context.sessionID)) return []
      return [binding]
    },
  }
}

async function executePublish(
  request: ToolRequest,
  baseUrl: string,
  authToken: string,
  fetchImpl: FetchLike,
): Promise<{ ok: boolean; output: string; errorCode?: "tool_failed" | "invalid_input"; status?: "failed" }> {
  const filePath = normalizeWorkspaceRelativePath(request.input.filePath)
  if (!filePath) return failure("invalid_input", "filePath 必须是当前会话工作区根目录下的规范化相对文件路径，例如 artifacts/a.md；不能是绝对路径、./ 前缀、路径穿越或目录")
  const title = request.input.title
  if (title !== undefined && typeof title !== "string") return failure("invalid_input", "title 必须是字符串")
  const idempotencyKey = `publish-preview:${createHash("sha256")
    .update(`${request.sessionID}\0${filePath.trim()}`)
    .digest("hex")}`
  const controller = new AbortController()
  const abort = () => controller.abort(request.signal?.reason)
  request.signal?.addEventListener("abort", abort, { once: true })
  try {
    const response = await fetchImpl(`${baseUrl}/api/internal/nexum/article-shares`, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${authToken}`,
        "Content-Type": "application/json",
        "X-Nexum-Runtime-Session": request.sessionID,
        "Idempotency-Key": idempotencyKey,
      },
      body: JSON.stringify({
        sourcePath: filePath.trim(),
        ...(typeof title === "string" && title.trim() ? { title: title.trim() } : {}),
      }),
      signal: controller.signal,
    })
    const body = await readJson(response)
    if (!response.ok) {
      return failure("tool_failed", String(body?.code ?? body?.errorCode ?? "ARTICLE_SHARE_PUBLISH_FAILED"))
    }
    const data = body?.data
    if (!data || typeof data !== "object" || typeof (data as Record<string, unknown>).publicUrl !== "string") {
      return failure("tool_failed", "平台未返回公开预览地址")
    }
    const article = data as Record<string, unknown>
    return { ok: true, output: JSON.stringify({ publicUrl: article.publicUrl, title: article.title, expiresAt: article.expiresAt }) }
  } catch (error) {
    if (request.signal?.aborted) throw error
    return failure("tool_failed", "共享发布服务暂时不可用")
  } finally {
    request.signal?.removeEventListener("abort", abort)
  }
}

async function readJson(response: Response): Promise<Record<string, unknown>> {
  try {
    const value: unknown = await response.json()
    return value && typeof value === "object" && !Array.isArray(value) ? value as Record<string, unknown> : {}
  } catch {
    return {}
  }
}

function failure(errorCode: "tool_failed" | "invalid_input", output: string) {
  return { ok: false, output, errorCode, status: "failed" as const }
}

function normalizeWorkspaceRelativePath(value: unknown): string | undefined {
  if (typeof value !== "string") return undefined
  const path = value.trim()
  if (!path || path !== value || path.includes("\\") || path.startsWith("/")
    || path.startsWith("_sessions/")
    || isWindowsAbsolute(path) || path.endsWith("/")) return undefined
  const parts = path.split("/")
  if (parts.some((part) => !part || part === "." || part === "..")) return undefined
  return path
}

function isWindowsAbsolute(path: string): boolean {
  return path.length >= 3 && /^[A-Za-z]:\//.test(path)
}

function normalizePlatformBaseUrl(value: string): string {
  const trimmed = requireText(value, "NEXUM_PLATFORM_API_URL").replace(/\/+$/, "")
  const parsed = new URL(trimmed)
  if ((parsed.protocol !== "http:" && parsed.protocol !== "https:") || parsed.username || parsed.password || parsed.search || parsed.hash) {
    throw new Error("NEXUM_PLATFORM_API_URL must be a plain HTTP(S) origin")
  }
  return trimmed
}

function requireText(value: string, name: string): string {
  if (!value?.trim()) throw new Error(`${name} is required`)
  return value.trim()
}

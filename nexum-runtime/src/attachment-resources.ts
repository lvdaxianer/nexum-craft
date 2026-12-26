import type { NexumAttachmentResourcePort } from "nexum-ai/core"
import { homedir } from "node:os"
import { join } from "node:path"

const ATTACHMENT_API_PREFIX = "/api/experimental/nexum"

export type LoopbackAttachmentResourcesOptions = {
  baseUrl: () => string | undefined
  authToken: string
  fetcher?: typeof fetch
}

export function createLoopbackAttachmentResources(
  options: LoopbackAttachmentResourcesOptions,
): NexumAttachmentResourcePort {
  const fetcher = options.fetcher ?? fetch
  const endpoint = (sessionID: string, attachmentID: string, suffix: string) => {
    const baseUrl = options.baseUrl()
    if (!baseUrl) throw new Error("NEXUM_ATTACHMENT_BASE_URL_UNAVAILABLE")
    return `${baseUrl.replace(/\/+$/, "")}${ATTACHMENT_API_PREFIX}/session/${encodeURIComponent(sessionID)}` +
      `/attachments/${encodeURIComponent(attachmentID)}${suffix}`
  }
  const request = async (url: string, init?: RequestInit) => {
    const headers = new Headers(init?.headers)
    headers.set("accept", "application/json")
    headers.set("authorization", `Bearer ${options.authToken}`)
    const response = await fetcher(url, {
      ...init,
      headers,
      signal: init?.signal ?? AbortSignal.timeout(30_000),
    })
    if (!response.ok) throw new Error(`NEXUM_ATTACHMENT_HTTP_${response.status}`)
    return await response.json() as { data: unknown }
  }

  return {
    async search(input) {
      const body: Record<string, unknown> = { query: input.query }
      if (input.limit !== undefined) body.limit = input.limit
      if (input.maxChars !== undefined) body.maxChars = input.maxChars
      const payload = await request(endpoint(input.sessionID, input.attachmentID, "/search"), {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(body),
      })
      return payload.data as Awaited<ReturnType<NexumAttachmentResourcePort["search"]>>
    },
    async read(input) {
      const query = new URLSearchParams({ path: input.path })
      if (input.startLine !== undefined) query.set("startLine", String(input.startLine))
      if (input.endLine !== undefined) query.set("endLine", String(input.endLine))
      if (input.maxChars !== undefined) query.set("maxChars", String(input.maxChars))
      const payload = await request(
        `${endpoint(input.sessionID, input.attachmentID, "/read")}?${query.toString()}`,
      )
      return payload.data as Awaited<ReturnType<NexumAttachmentResourcePort["read"]>>
    },
  }
}

export function resolveAttachmentRoot(env: Record<string, string | undefined> = process.env): string {
  const explicit = env.NEXUM_ATTACHMENT_ROOT?.trim()
  if (explicit) return explicit
  const runtimeRoot = env.NEXUM_RUNTIME_ROOT?.trim()
  if (runtimeRoot) return join(runtimeRoot, "attachments")
  return join(homedir(), ".nexum", "attachments")
}

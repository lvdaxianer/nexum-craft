import { describe, expect, test } from "bun:test"
import type { NexumToolResolveContext, ToolRequest } from "nexum-ai/core"
import { PUBLISH_WORKSPACE_FILE_PREVIEW_TOOL_ID, createPublishWorkspaceFilePreviewToolResolver } from "./article-share-tool"

describe("publish workspace file preview tool", () => {
  test("exposes a bounded schema for the explicit sharing action", async () => {
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      fetchImpl: async () => new Response("{}", { status: 200 }),
    })

    const bindings = await resolver.resolve(context())

    expect(bindings).toHaveLength(1)
    expect(bindings[0].definition).toEqual({
      name: PUBLISH_WORKSPACE_FILE_PREVIEW_TOOL_ID,
      description: expect.stringContaining("明确要求分享"),
      parameters: {
        type: "object",
        properties: {
          filePath: { type: "string", description: expect.any(String) },
          title: { type: "string", description: expect.any(String) },
        },
        required: ["filePath"],
        additionalProperties: false,
      },
    })
    expect(bindings[0].definition.description).toContain("当前会话工作区根目录下的相对文件路径")
    expect(bindings[0].definition.description).toContain("artifacts/a.md")
    expect(bindings[0].definition.description).toContain("_sessions/<sessionId>/ 前缀")
  })

  test("rejects non-canonical path forms before calling the platform", async () => {
    let calls = 0
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      fetchImpl: async () => {
        calls += 1
        return new Response(JSON.stringify({
          data: { publicUrl: "https://cloud.example.com/share/articles/token" },
        }), { status: 201 })
      },
    })
    const [binding] = await resolver.resolve(context())

    for (const filePath of ["./artifacts/a.md", "/tmp/a.md", "_sessions/runtime-session-1/artifacts/a.md", "../a.md", "artifacts/"]) {
      const result = await binding.execute(request({ filePath }))
      expect(result).toMatchObject({ ok: false, errorCode: "invalid_input", status: "failed" })
    }
    expect(calls).toBe(0)
  })

  test("posts any relative file path and returns the real public URL", async () => {
    let captured: { url: string; init?: RequestInit } | undefined
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal/",
      authToken: "runtime-token",
      fetchImpl: async (input, init) => {
        captured = { url: String(input), init }
        return new Response(JSON.stringify({
          success: true,
          data: {
            publicUrl: "https://cloud.example.com/share/articles/token-1",
            title: "文章",
            expiresAt: "2027-01-04T00:00:00Z",
          },
        }), { status: 201, headers: { "content-type": "application/json" } })
      },
    })
    const [binding] = await resolver.resolve(context())

    const result = await binding.execute(request({ filePath: "exports/release-notes.pdf", title: "发布说明" }))

    expect(result).toMatchObject({ ok: true })
    expect(result.output).toContain("https://cloud.example.com/share/articles/token-1")
    expect(captured?.url).toBe("http://platform.internal/api/internal/nexum/article-shares")
    expect(captured?.init?.headers).toMatchObject({
      Authorization: "Bearer runtime-token",
      "X-Nexum-Runtime-Session": "runtime-session-1",
      "Idempotency-Key": expect.stringMatching(/^publish-preview:/),
    })
    expect(JSON.parse(String(captured?.init?.body))).toEqual({
      sourcePath: "exports/release-notes.pdf",
      title: "发布说明",
    })
  })

  test("translates platform errors without exposing response internals", async () => {
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      fetchImpl: async () => new Response(JSON.stringify({ code: "ARTICLE_SHARE_PATH_INVALID" }), { status: 422 }),
    })
    const [binding] = await resolver.resolve(context())

    const result = await binding.execute(request({ filePath: "article.md" }))

    expect(result).toMatchObject({ ok: false, status: "failed", errorCode: "tool_failed" })
    expect(result.output).toContain("ARTICLE_SHARE_PATH_INVALID")
  })

  test("translates the platform errorCode field used by the Spring API", async () => {
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      fetchImpl: async () => new Response(JSON.stringify({ errorCode: "ARTICLE_SHARE_NOT_FOUND" }), { status: 404 }),
    })
    const [binding] = await resolver.resolve(context())

    const result = await binding.execute(request({ filePath: "article.md" }))

    expect(result).toMatchObject({ ok: false, status: "failed", errorCode: "tool_failed" })
    expect(result.output).toContain("ARTICLE_SHARE_NOT_FOUND")
  })

  test("accepts text, configuration, office and unknown binary paths", async () => {
    const paths = ["notes/readme.txt", "config/application.properties", "docs/manual.docx", "reports/budget.xlsx", "archives/source.zip"]
    const submitted: string[] = []
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      fetchImpl: async (_input, init) => {
        submitted.push(String((JSON.parse(String(init?.body)) as { sourcePath: string }).sourcePath))
        return new Response(JSON.stringify({ success: true, data: { publicUrl: "https://cloud.example.com/share/articles/token" } }), { status: 201 })
      },
    })
    const [binding] = await resolver.resolve(context())

    for (const filePath of paths) await binding.execute(request({ filePath }))

    expect(submitted).toEqual(paths)
  })
})

function context(): NexumToolResolveContext {
  return { sessionID: "runtime-session-1", attachments: [] }
}

function request(input: Record<string, unknown>): ToolRequest {
  return { sessionID: "runtime-session-1", toolName: PUBLISH_WORKSPACE_FILE_PREVIEW_TOOL_ID,
    action: "publish", resource: "workspace-file", input }
}

import { describe, expect, test } from "bun:test"
import { join } from "node:path"
import {
  createLoopbackAttachmentResources,
  resolveAttachmentRoot,
} from "../src/attachment-resources"

describe("loopback attachment resources", () => {
  test("calls search and read endpoints over HTTP with service auth and range params", async () => {
    const requests: { method: string; url: URL; authorization: string | null; body: unknown }[] = []
    const httpServer = Bun.serve({
      hostname: "127.0.0.1",
      port: 0,
      fetch: async (request) => {
        const url = new URL(request.url)
        requests.push({
          method: request.method,
          url,
          authorization: request.headers.get("authorization"),
          body: request.method === "POST" ? await request.json() : undefined,
        })
        if (url.pathname.endsWith("/search")) {
          return Response.json({ data: [{ attachmentID: "att_1", path: "a.csv", content: "x", score: 1 }] })
        }
        if (url.pathname.endsWith("/read")) {
          return Response.json({ data: { attachmentID: "att_1", path: "a.csv", content: "line2" } })
        }
        return Response.json({ message: "not ready" }, { status: 409 })
      },
    })
    try {
      const port = createLoopbackAttachmentResources({
        baseUrl: () => httpServer.url.origin,
        authToken: "runtime-secret",
      })

      const searched = await port.search({ sessionID: "s 1", attachmentID: "att_1", query: "name", limit: 5 })
      expect(searched).toEqual([{ attachmentID: "att_1", path: "a.csv", content: "x", score: 1 }])
      expect(requests[0]?.method).toBe("POST")
      expect(requests[0]?.url.pathname).toBe(
        "/api/experimental/nexum/session/s%201/attachments/att_1/search",
      )
      expect(requests[0]?.authorization).toBe("Bearer runtime-secret")
      expect(requests[0]?.body).toEqual({ query: "name", limit: 5 })

      const read = await port.read({
        sessionID: "s1",
        attachmentID: "att_1",
        path: "a.csv",
        startLine: 2,
        endLine: 5,
        maxChars: 500,
      })
      expect(read.content).toBe("line2")
      expect(requests[1]?.method).toBe("GET")
      expect(requests[1]?.url.pathname).toBe("/api/experimental/nexum/session/s1/attachments/att_1/read")
      expect(requests[1]?.url.searchParams.get("path")).toBe("a.csv")
      expect(requests[1]?.url.searchParams.get("startLine")).toBe("2")
      expect(requests[1]?.url.searchParams.get("endLine")).toBe("5")
      expect(requests[1]?.url.searchParams.get("maxChars")).toBe("500")
    } finally {
      httpServer.stop(true)
    }
  })

  test("fails clearly when the server URL is not ready or HTTP fails", async () => {
    const unavailable = createLoopbackAttachmentResources({
      baseUrl: () => undefined,
      authToken: "runtime-secret",
    })
    await expect(unavailable.read({ sessionID: "s1", attachmentID: "att_1", path: "a.csv" })).rejects.toThrow(
      "NEXUM_ATTACHMENT_BASE_URL_UNAVAILABLE",
    )

    const httpServer = Bun.serve({
      hostname: "127.0.0.1",
      port: 0,
      fetch: () => Response.json({ message: "not ready" }, { status: 409 }),
    })
    try {
      const failing = createLoopbackAttachmentResources({
        baseUrl: () => httpServer.url.origin,
        authToken: "runtime-secret",
      })
      await expect(
        failing.search({ sessionID: "s1", attachmentID: "att_1", query: "a" }),
      ).rejects.toThrow("NEXUM_ATTACHMENT_HTTP_409")
    } finally {
      httpServer.stop(true)
    }
  })
})

describe("resolveAttachmentRoot", () => {
  test("prefers NEXUM_ATTACHMENT_ROOT, then NEXUM_RUNTIME_ROOT, then the upstream home default", () => {
    expect(resolveAttachmentRoot({ NEXUM_ATTACHMENT_ROOT: " /data/attachments " })).toBe("/data/attachments")
    expect(resolveAttachmentRoot({ NEXUM_RUNTIME_ROOT: "/srv/nexum-runtime" })).toBe(
      join("/srv/nexum-runtime", "attachments"),
    )
    expect(resolveAttachmentRoot({})).toMatch(/\.nexum\/attachments$/)
  })
})

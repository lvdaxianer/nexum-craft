import { describe, expect, test } from "bun:test"
import { createLocalPluginSource } from "nexum-ai/application"
import { dirname, resolve } from "node:path"
import { fileURLToPath } from "node:url"
import { createTokenUsageHook } from "../plugins/token-usage/index"

const pluginRoot = resolve(dirname(fileURLToPath(import.meta.url)), "../plugins")

describe("token usage plugin", () => {
  test("is discoverable by the Nexum plugin registry", async () => {
    const candidates = await createLocalPluginSource([pluginRoot]).discover()

    expect(candidates).toHaveLength(1)
    expect(candidates[0].manifest.id).toBe("token-usage")
  })

  test("forwards run.usage with trusted extension context", async () => {
    const requests: Request[] = []
    const hook = createTokenUsageHook({
      sinkUrl: "http://spring.test/api/internal/nexum/token-usage",
      sinkToken: "sink-token",
      fetch: async (input, init) => {
        requests.push(new Request(input, init))
        return new Response(null, { status: 202 })
      },
    })

    await hook.handle({
      protocol: "nexum.plugin-hook.v1",
      eventID: "event-1",
      eventType: "run.usage",
      occurredAt: "2026-12-06T10:00:00.000Z",
      sessionID: "session-1",
      runID: "run-1",
      extensionContext: {
        platformId: "platform-1",
        userId: "user-1",
        projectId: "project-1",
      },
      data: { totalTokens: 12 },
    })

    expect(requests).toHaveLength(1)
    expect(requests[0].headers.get("Authorization")).toBe("Bearer sink-token")
    expect(await requests[0].json()).toMatchObject({ eventID: "event-1", data: { totalTokens: 12 } })
  })
})

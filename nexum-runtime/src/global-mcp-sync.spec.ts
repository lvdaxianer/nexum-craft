import { describe, expect, test } from "bun:test"
import type { McpRegistry, McpServer, McpServerConfig } from "nexum-ai/core"
import {
  createPlatformMcpConfigFetcher,
  createGlobalMcpSynchronizer,
  type PlatformMcpActiveConfig,
} from "./global-mcp-sync"

describe("global MCP synchronizer", () => {
  test("fetches active config through the internal service boundary", async () => {
    let receivedUrl = ""
    let receivedHeaders: HeadersInit | undefined
    const fetcher = createPlatformMcpConfigFetcher({
      platformApiUrl: "http://backend.internal/",
      authToken: "runtime-token",
      platformId: "platform-a",
      fetch: async (input, init) => {
        receivedUrl = String(input)
        receivedHeaders = init?.headers
        return new Response(JSON.stringify({
          code: "OK", message: "操作成功", data: activeConfig(1, "weather"),
        }), { status: 200, headers: { "Content-Type": "application/json" } })
      },
    })

    const result = await fetcher()

    expect(result.platformId).toBe("platform-a")
    expect(receivedUrl).toBe("http://backend.internal/api/internal/nexum/mcps/active")
    expect(new Headers(receivedHeaders).get("Authorization")).toBe("Bearer runtime-token")
    expect(new Headers(receivedHeaders).get("X-Nexum-Platform-Id")).toBe("platform-a")
  })

  test("rejects a non-success envelope before synchronizing", async () => {
    const fetcher = createPlatformMcpConfigFetcher({
      platformApiUrl: "http://backend.internal",
      authToken: "runtime-token",
      platformId: "platform-a",
      fetch: async () => new Response(JSON.stringify({
        code: "DELIVERY_NEXUM_UNAVAILABLE", message: "Runtime 暂不可用", data: {},
      }), { status: 200 }),
    })

    await expect(fetcher()).rejects.toThrow("MCP_PLATFORM_INVALID_ENVELOPE")
  })

  test("registers approved servers in the global scope", async () => {
    const registry = fakeRegistry()
    const sync = createGlobalMcpSynchronizer(registry, async () => activeConfig(1, "weather"), 30_000, "platform-a")

    const state = await sync.sync()

    expect(state.degraded).toBe(false)
    expect(state.revision).toBe(1)
    expect(state.serverIds).toEqual(["weather"])
    expect(registry.configs.get("weather")?.scope).toEqual({ kind: "global" })
  })

  test("skips registry rebuild when revision is unchanged", async () => {
    const registry = fakeRegistry()
    const sync = createGlobalMcpSynchronizer(registry, async () => activeConfig(2, "weather"), 30_000, "platform-a")

    await sync.sync()
    await sync.sync()

    expect(registry.registerCount).toBe(1)
  })

  test("keeps the last known good registry after a failed replacement", async () => {
    const registry = fakeRegistry("new-server")
    let current = activeConfig(1, "weather")
  const sync = createGlobalMcpSynchronizer(registry, async () => current, 30_000, "platform-a")

    await sync.sync()
    current = activeConfig(2, "new-server")
    const state = await sync.sync()

    expect(state.degraded).toBe(true)
    expect(registry.configs.has("weather")).toBe(true)
    expect(registry.configs.has("new-server")).toBe(false)
  })

  test("rejects a response for another platform before registration", async () => {
    const registry = fakeRegistry()
    const sync = createGlobalMcpSynchronizer(registry, async () => ({
      ...activeConfig(1, "weather"), platformId: "platform-b",
    }), 30_000, "platform-a")

    const state = await sync.sync()

    expect(state.degraded).toBe(true)
    expect(registry.configs.size).toBe(0)
  })

  test("keeps last known good servers after an active-config fetch failure", async () => {
    const registry = fakeRegistry()
    let shouldFail = false
    const sync = createGlobalMcpSynchronizer(registry, async () => {
      if (shouldFail) throw new Error("MCP_PLATFORM_HTTP_503")
      return activeConfig(1, "weather")
    }, 30_000, "platform-a")

    await sync.sync()
    shouldFail = true
    const state = await sync.sync()

    expect(state.degraded).toBe(true)
    expect(state.serverIds).toEqual(["weather"])
    expect(registry.configs.has("weather")).toBe(true)
  })
})

function activeConfig(revision: number, id: string): PlatformMcpActiveConfig {
  return {
    platformId: "platform-a",
    revision,
    servers: [{
      id, name: id, version: 1, transport: "HTTP", url: "https://example.com/mcp",
      headers: {}, command: "", args: [], cwd: "", env: {},
    }],
  }
}

function fakeRegistry(failingId?: string): McpRegistry & {
  configs: Map<string, McpServerConfig>
  registerCount: number
} {
  const configs = new Map<string, McpServerConfig>()
  let registerCount = 0
  const server = (config: McpServerConfig): McpServer => ({
    id: config.id, name: config.name, transport: config.transport, scope: config.scope,
    status: "connected",
  })
  const registry = {
    configs,
    get registerCount() {
      return registerCount
    },
    register: async (config: McpServerConfig) => {
      registerCount += 1
      configs.set(config.id, config)
      return server(config)
    },
    connect: async (id: string) => {
      if (id === failingId) throw new Error("MCP_CONNECT_FAILED")
      const config = configs.get(id)
      if (!config) throw new Error("MCP_NOT_FOUND")
      return server(config)
    },
    remove: async (id: string) => {
      configs.delete(id)
    },
    close: async () => undefined,
    listServers: async () => [...configs.values()].map(server),
    get: async (id: string) => configs.has(id) ? server(configs.get(id)!) : undefined,
    disconnect: async () => undefined,
    setDisabled: async (id: string) => server(configs.get(id)!),
    subscribe: () => () => undefined,
    listTools: async () => [],
    listResources: async () => [],
    listPrompts: async () => [],
    callTool: async () => ({ content: [] }),
    subscribeToolsChanged: () => () => undefined,
  } as unknown as McpRegistry & {
    configs: Map<string, McpServerConfig>
    registerCount: number
  }
  return registry
}

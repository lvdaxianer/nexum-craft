import {
  type McpRegistry,
  type McpServerConfig,
  isUnsafeMcpHostname,
} from "nexum-ai/core"
import type { NexumMcpRuntime } from "nexum-ai/application"

const DEFAULT_TIMEOUT_MS = 10_000
const DEFAULT_INTERVAL_MS = 30_000
const MAX_SERVERS = 128
const MAX_ERROR_LENGTH = 240

export type PlatformMcpServer = {
  id: string
  name: string
  version: number
  transport: "HTTP" | "STDIO"
  url: string
  headers: Record<string, string>
  command: string
  args: string[]
  cwd: string
  env: Record<string, string>
}

export type PlatformMcpActiveConfig = {
  platformId: string
  revision: number
  servers: PlatformMcpServer[]
}

export type GlobalMcpSyncState = {
  revision: number
  degraded: boolean
  lastError?: string
  lastSyncAt?: number
  serverIds: string[]
}

export type GlobalMcpRuntimeOptions = {
  platformApiUrl: string
  authToken: string
  platformId: string
  fetch?: PlatformFetch
  requestTimeoutMs?: number
  syncIntervalMs?: number
}

type PlatformFetch = (
  input: RequestInfo | URL,
  init?: RequestInit,
) => Promise<Response>

export type GlobalMcpSynchronizer = {
  sync: () => Promise<GlobalMcpSyncState>
  start: () => Promise<GlobalMcpSyncState>
  state: () => GlobalMcpSyncState
  close: () => Promise<void>
}

/**
 * 创建平台 active-config 拉取器，始终携带 Runtime 身份和平台范围。
 *
 * @param options 平台 MCP 同步配置
 * @returns 受控 active-config 拉取函数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function createPlatformMcpConfigFetcher(options: GlobalMcpRuntimeOptions): () => Promise<PlatformMcpActiveConfig> {
  const request = options.fetch ?? fetch
  const endpoint = `${options.platformApiUrl.replace(/\/+$/, "")}/api/internal/nexum/mcps/active`
  return async () => {
    const signal = AbortSignal.timeout(options.requestTimeoutMs ?? DEFAULT_TIMEOUT_MS)
    const response = await request(endpoint, {
      method: "GET",
      headers: {
        Authorization: `Bearer ${options.authToken}`,
        "X-Nexum-Platform-Id": options.platformId,
      },
      signal,
    })
    if (!response.ok) throw new Error(`MCP_PLATFORM_HTTP_${response.status}`)
    const envelope: unknown = await response.json()
    return validateActiveConfig(extractData(envelope), options.platformId)
  }
}

/**
 * 创建平台级 MCP Runtime 适配器，阻止无意的项目级注册。
 *
 * @param registry 原生 MCP Registry
 * @returns Nexum 应用层 MCP Runtime 适配器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function createGlobalMcpRuntime(registry: McpRegistry): NexumMcpRuntime {
  const global = { kind: "global" as const }
  return {
    registerGlobal: (config) => registry.register({ ...config, scope: global }),
    registerSession: (sessionID, config) => registry.register({
      ...config, scope: { kind: "session", sessionID },
    }),
    connect: (serverID, scope) => registry.connect(serverID, scope),
    setDisabled: (serverID, scope, disabled) => registry.setDisabled(serverID, scope, disabled),
    remove: (serverID, scope) => registry.remove(serverID, scope),
    removeSession: async (sessionID) => {
      const scope = { kind: "session" as const, sessionID }
      const servers = await registry.listServers({ sessionID })
      await Promise.all(servers.map((server) => registry.remove(server.id, scope)))
    },
  }
}

/**
 * 创建 revision 驱动的全局 MCP 同步器。
 *
 * @param registry 原生 MCP Registry
 * @param fetchActive 平台 active-config 拉取函数
 * @param intervalMs 周期同步间隔
 * @returns 可启动和关闭的同步器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
export function createGlobalMcpSynchronizer(
  registry: McpRegistry,
  fetchActive: () => Promise<PlatformMcpActiveConfig>,
  intervalMs = DEFAULT_INTERVAL_MS,
  expectedPlatformId?: string,
): GlobalMcpSynchronizer {
  let current = new Map<string, McpServerConfig>()
  let revision = -1
  let timer: ReturnType<typeof setInterval> | undefined
  let currentState: GlobalMcpSyncState = { revision, degraded: false, serverIds: [] }

  const sync = async (): Promise<GlobalMcpSyncState> => {
    try {
      const active = await fetchActive()
      if (expectedPlatformId && active.platformId !== expectedPlatformId) {
        throw new Error("MCP_PLATFORM_SCOPE_MISMATCH")
      }
      if (active.revision === revision) {
        currentState = { ...currentState, degraded: false, lastError: undefined, lastSyncAt: Date.now() }
        return currentState
      }
      const next = new Map(active.servers.map((server) => [server.id, toServerConfig(server)]))
      await replaceRegistry(registry, current, next)
      current = next
      revision = active.revision
      currentState = { revision, degraded: false, lastSyncAt: Date.now(), serverIds: [...next.keys()] }
    } catch (error) {
      currentState = { ...currentState, degraded: true, lastError: safeError(error) }
    }
    return currentState
  }

  const start = async (): Promise<GlobalMcpSyncState> => {
    if (!timer) timer = setInterval(() => void sync(), Math.max(1_000, intervalMs))
    return sync()
  }

  return {
    sync,
    start,
    state: () => ({ ...currentState, serverIds: [...currentState.serverIds] }),
    close: async () => {
      if (timer) clearInterval(timer)
      timer = undefined
      await registry.close()
    },
  }
}

function extractData(value: unknown): unknown {
  if (!isRecord(value) || value.code !== "OK" || !("data" in value)) {
    throw new Error("MCP_PLATFORM_INVALID_ENVELOPE")
  }
  return value.data
}

function validateActiveConfig(value: unknown, expectedPlatformId: string): PlatformMcpActiveConfig {
  if (!isRecord(value) || value.platformId !== expectedPlatformId) {
    throw new Error("MCP_PLATFORM_INVALID_CONFIG")
  }
  const revision = value.revision
  const rawServers = value.servers
  if (typeof revision !== "number" || !Number.isInteger(revision) || revision < 0
    || !Array.isArray(rawServers) || rawServers.length > MAX_SERVERS) {
    throw new Error("MCP_PLATFORM_INVALID_CONFIG")
  }
  const servers = rawServers.map((server) => validateServer(server))
  const ids = new Set(servers.map((server) => server.id))
  if (ids.size !== servers.length) throw new Error("MCP_PLATFORM_DUPLICATE_SERVER")
  return { platformId: expectedPlatformId, revision, servers }
}

function validateServer(value: unknown): PlatformMcpServer {
  if (!isRecord(value) || typeof value.id !== "string" || !value.id.trim()
    || typeof value.name !== "string" || !value.name.trim()
    || typeof value.version !== "number" || !Number.isInteger(value.version)
    || value.version < 1 || (value.transport !== "HTTP" && value.transport !== "STDIO")) {
    throw new Error("MCP_PLATFORM_INVALID_SERVER")
  }
  const version = value.version
  const transport = value.transport
  const server = {
    id: value.id, name: value.name, version, transport,
    url: text(value.url), headers: stringMap(value.headers), command: text(value.command),
    args: stringList(value.args), cwd: text(value.cwd), env: stringMap(value.env),
  } satisfies PlatformMcpServer
  if (server.transport === "HTTP") validateHttpServer(server)
  else validateStdioServer(server)
  return server
}

function validateHttpServer(server: PlatformMcpServer): void {
  const url = new URL(server.url)
  if (!/^https?:$/.test(url.protocol) || isUnsafeMcpHostname(url.hostname)) {
    throw new Error("MCP_PLATFORM_UNSAFE_URL")
  }
}

function validateStdioServer(server: PlatformMcpServer): void {
  if (!server.command || /[\u0000\s;&|`$<>]/.test(server.command) || server.command.includes("..")) {
    throw new Error("MCP_PLATFORM_UNSAFE_COMMAND")
  }
}

function toServerConfig(server: PlatformMcpServer): McpServerConfig {
  const scope = { kind: "global" as const }
  if (server.transport === "HTTP") {
    return { id: server.id, name: server.name, transport: "http", url: server.url,
      headers: server.headers, protocol: "auto", scope, timeoutMs: DEFAULT_TIMEOUT_MS }
  }
  return { id: server.id, name: server.name, transport: "stdio", command: server.command,
    args: server.args, cwd: server.cwd || undefined, env: server.env, scope,
    timeoutMs: DEFAULT_TIMEOUT_MS }
}

async function replaceRegistry(
  registry: McpRegistry,
  previous: Map<string, McpServerConfig>,
  next: Map<string, McpServerConfig>,
): Promise<void> {
  const changed = [...next.keys()].filter((id) => JSON.stringify(previous.get(id)) !== JSON.stringify(next.get(id)))
  const removed = [...previous.keys()].filter((id) => !next.has(id))
  try {
    await Promise.all([...removed, ...changed].map((id) => registry.remove(id, { kind: "global" })))
    for (const id of [...changed, ...next.keys()].filter((value, index, all) => all.indexOf(value) === index)) {
      if (!previous.has(id) || changed.includes(id)) {
        await registry.register(next.get(id)!)
        await registry.connect(id, { kind: "global" })
      }
    }
  } catch (error) {
    await restoreRegistry(registry, previous, next)
    throw error
  }
}

async function restoreRegistry(
  registry: McpRegistry,
  previous: Map<string, McpServerConfig>,
  attempted: Map<string, McpServerConfig>,
): Promise<void> {
  const ids = new Set([...attempted.keys(), ...previous.keys()])
  await Promise.all([...ids].map((id) => registry.remove(id, { kind: "global" }).catch(() => undefined)))
  for (const [id, config] of previous) {
    await registry.register(config).catch(() => undefined)
    await registry.connect(id, { kind: "global" }).catch(() => undefined)
  }
}

function safeError(error: unknown): string {
  const message = error instanceof Error ? error.message : "MCP_SYNC_FAILED"
  return message.slice(0, MAX_ERROR_LENGTH)
}

function text(value: unknown): string {
  return typeof value === "string" ? value : ""
}

function stringList(value: unknown): string[] {
  return Array.isArray(value) && value.every((item) => typeof item === "string") ? [...value] : []
}

function stringMap(value: unknown): Record<string, string> {
  if (!isRecord(value)) return {}
  return Object.fromEntries(Object.entries(value).filter(
    (entry): entry is [string, string] => typeof entry[1] === "string",
  ))
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value)
}

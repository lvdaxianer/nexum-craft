import {
  createLocalPluginSource,
  createLocalRuntime,
  createNexumPluginRegistry,
  type NexumApplicationPluginRegistry,
  type NexumDefaultRuntime,
  type NexumMcpRuntime,
} from "nexum-ai/application"
import { createMcpRegistry, type McpConnector, type McpRegistry, type NexumAttachmentResourcePort, type NexumLoopHookPort, type NexumToolResolver } from "nexum-ai/core"
import { createAttachmentToolResolver } from "nexum-ai/function-calling/attachment"
import type { AttachmentDataSourcePort } from "nexum-ai/function-calling/ports"
import { createMcpSdkConnector, createOpenAICompatibleModelPort } from "nexum-ai/integrations"
import { createPostgresPersistence, type PostgresPersistence } from "nexum-ai/persistence/postgres"
import { createRequirementOrchestrationPluginSource } from "nexum-ai/requirement-orchestration"
import { dirname, resolve } from "node:path"
import { fileURLToPath } from "node:url"
import { ensureAttachmentReadPolicy } from "./attachment-policy"
import { createGoalModePermissionBroker } from "./goal-mode-permission-broker"
import { createDeliveryGoalVerifier } from "./goal-verifier"
import { withPendingToolRecovery } from "./recovery-safe-coding-loop"
import {
  createGlobalMcpRuntime,
  createGlobalMcpSynchronizer,
  createPlatformMcpConfigFetcher,
  type GlobalMcpRuntimeOptions,
  type GlobalMcpSynchronizer,
} from "./global-mcp-sync"

const pluginRoot = resolve(dirname(fileURLToPath(import.meta.url)), "../plugins")
// 平台自带插件无需用户逐次授权，必须在会话创建时自动激活。
export const DELIVERY_AUTOMATIC_PLUGIN_IDS = ["requirement-orchestration", "token-usage"] as const

/**
 * 创建交付运行时使用的插件注册表。
 *
 * @returns 包含本地 Token Usage 与内置需求编排插件的注册表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
export function createDeliveryPluginRegistry(): NexumApplicationPluginRegistry {
  return createNexumPluginRegistry({
    sources: [
      createLocalPluginSource([pluginRoot]),
      createRequirementOrchestrationPluginSource(),
    ],
  })
}

export type RuntimeModel = {
  id: string
  baseUrl: string
  model: string
  apiKey?: string
  credentialRef?: string
}

export type RuntimeBundle = {
  runtime: NexumDefaultRuntime
  persistence: PostgresPersistence
  modelId?: string
  mcpSynchronizer?: GlobalMcpSynchronizer
}

export type RuntimeDatabaseConfig = {
  databaseUrl: string
  maxConnections?: number
  connectTimeoutMs?: number
  queryTimeoutMs?: number
  transactionTimeoutMs?: number
  closeTimeoutMs?: number
}

export type RuntimeToolOptions = {
  attachmentResources?: NexumAttachmentResourcePort
  attachmentDataSource?: AttachmentDataSourcePort
  toolResolvers?: readonly NexumToolResolver[]
  loopHooks?: NexumLoopHookPort
  globalMcp?: GlobalMcpRuntimeOptions
}

export async function createDeliveryRuntime(
  model: RuntimeModel | undefined,
  database: RuntimeDatabaseConfig,
  options: RuntimeToolOptions = {},
): Promise<RuntimeBundle> {
  if (model && (!model.id.trim() || !model.baseUrl.trim() || !model.model.trim())) {
    throw new Error("NEXUM_MODEL_UNAVAILABLE")
  }
  if (!database.databaseUrl.trim()) {
    throw new Error("NEXUM_DATABASE_URL is required")
  }

  const persistence = await createPostgresPersistence(database)
  const attachmentToolResolvers = options.attachmentDataSource
    ? [createAttachmentToolResolver({ dataSource: options.attachmentDataSource })]
    : []
  const toolResolvers = [...attachmentToolResolvers, ...(options.toolResolvers ?? [])]
  const mcpContext = options.globalMcp ? createGlobalMcpContext(options.globalMcp) : undefined
  try {
    await ensureAttachmentReadPolicy(persistence.permissionPolicyStore)
    const permissionBroker = createGoalModePermissionBroker({
      policyStore: persistence.permissionPolicyStore,
      sessionStore: persistence.sessionStore,
      interactionStore: persistence.interactionStore,
    })
    const goalVerifier = createDeliveryGoalVerifier({ modelConfig: persistence.modelConfig })
    if (model) {
      await persistence.modelConfig.upsert({
        id: model.id,
        kind: "llm",
        capabilities: ["text", "streaming", "tool_calling"],
        baseUrl: model.baseUrl,
        model: model.model,
        ...(model.apiKey ? { credential: model.apiKey } : {}),
        ...(model.credentialRef ? { credentialRef: model.credentialRef } : {}),
      })
      const resolved = await persistence.modelConfig.getById(model.id)
      if (!resolved) {
        throw new Error("NEXUM_MODEL_UNAVAILABLE")
      }

      const modelPort = createOpenAICompatibleModelPort({
        config: persistence.modelConfig,
        modelID: model.id,
      })
      const runtime = createLocalRuntime({
        persistence,
        dataDirectory: runtimeDataDirectory(),
        skillRoot: skillStorageRoot(),
        model: modelPort,
        modelConfig: persistence.modelConfig,
        permissionBroker,
        goalVerifier,
        pluginRegistry: createDeliveryPluginRegistry(),
        automaticLoopPluginIDs: DELIVERY_AUTOMATIC_PLUGIN_IDS,
        attachmentResources: options.attachmentResources,
        ...(toolResolvers.length > 0 ? { toolResolvers } : {}),
        ...(options.loopHooks ? { loopHooks: options.loopHooks } : {}),
        ...(mcpContext ? mcpOptions(mcpContext) : {}),
      })
      Object.assign(runtime, { codingLoop: withPendingToolRecovery(runtime.codingLoop, {
        messageStore: runtime.messageStore,
        executionStore: runtime.executionStore,
        sessions: runtime.sessionService,
      }) })
      return finalizeRuntime(runtime, persistence, mcpContext, resolved.id)
    }
    const runtime = createLocalRuntime({
      persistence,
      dataDirectory: runtimeDataDirectory(),
      skillRoot: skillStorageRoot(),
      modelConfig: persistence.modelConfig,
      permissionBroker,
      goalVerifier,
      pluginRegistry: createDeliveryPluginRegistry(),
      automaticLoopPluginIDs: DELIVERY_AUTOMATIC_PLUGIN_IDS,
      attachmentResources: options.attachmentResources,
      ...(toolResolvers.length > 0 ? { toolResolvers } : {}),
      ...(options.loopHooks ? { loopHooks: options.loopHooks } : {}),
      ...(mcpContext ? mcpOptions(mcpContext) : {}),
    })
    Object.assign(runtime, { codingLoop: withPendingToolRecovery(runtime.codingLoop, {
      messageStore: runtime.messageStore,
      executionStore: runtime.executionStore,
      sessions: runtime.sessionService,
    }) })
    return finalizeRuntime(runtime, persistence, mcpContext)
  } catch (error) {
    await mcpContext?.synchronizer.close().catch(() => undefined)
    await persistence.close()
    throw error
  }
}

type GlobalMcpContext = {
  connector: McpConnector
  registry: McpRegistry
  runtime: NexumMcpRuntime
  synchronizer: GlobalMcpSynchronizer
}

function createGlobalMcpContext(options: GlobalMcpRuntimeOptions): GlobalMcpContext {
  const connector = createMcpSdkConnector()
  const registry = createMcpRegistry({ connector, autoConnect: false })
  const fetchActive = createPlatformMcpConfigFetcher(options)
  return {
    connector,
    registry,
    runtime: createGlobalMcpRuntime(registry),
    synchronizer: createGlobalMcpSynchronizer(
      registry, fetchActive, options.syncIntervalMs,
      options.platformId,
    ),
  }
}

function mcpOptions(context: GlobalMcpContext) {
  return {
    mcp: context.registry,
    mcpConnector: context.connector,
    mcpRuntime: context.runtime,
  }
}

async function finalizeRuntime(
  runtime: NexumDefaultRuntime,
  persistence: PostgresPersistence,
  context: GlobalMcpContext | undefined,
  modelId?: string,
): Promise<RuntimeBundle> {
  if (context) await context.synchronizer.start()
  return {
    runtime,
    persistence,
    ...(modelId ? { modelId } : {}),
    ...(context ? { mcpSynchronizer: context.synchronizer } : {}),
  }
}

function runtimeDataDirectory(): string | undefined {
  const value = process.env.NEXUM_RUNTIME_ROOT?.trim()
  return value || undefined
}

function skillStorageRoot(): string | undefined {
  const value = process.env.NEXUM_SKILL_STORAGE_ROOT?.trim()
  return value || undefined
}

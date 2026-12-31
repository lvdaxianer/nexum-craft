import { startNexumServer } from "nexum-ai/server"
import {
  createLoopbackAttachmentResources,
  resolveAttachmentRoot,
} from "./attachment-resources"
import { createFileAttachmentDataSource } from "./attachment-data-source"
import { createPublishWorkspaceFilePreviewToolResolver } from "./article-share-tool"
import { createArticleShareIntentGate } from "./article-share-intent"
import { assertPersistenceBoundary } from "./persistence-boundary"
import { createDeliveryRuntime, type RuntimeDatabaseConfig, type RuntimeModel } from "./runtime-factory"

const model = optionalBootstrapModel()

const port = parsePort(required("NEXUM_PORT"))
const authToken = required("NEXUM_AUTH_TOKEN")
const database = databaseConfig()
assertPersistenceBoundary({
  runtimeDatabaseUrl: database.databaseUrl,
  platformDatabaseUrl: process.env.NEXUM_PLATFORM_DATABASE_URL,
})
const attachmentRoot = resolveAttachmentRoot()
const attachmentMaxResourceBytes = optionalPositiveValue("NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES")
const attachmentMaxChunkBytes = optionalPositiveValue("NEXUM_ATTACHMENT_MAX_CHUNK_BYTES")
const platformApiUrl = required("NEXUM_PLATFORM_API_URL")
const platformId = required("NEXUM_PLATFORM_ID")
const articleShareIntentGate = createArticleShareIntentGate()
let serverBaseUrl: string | undefined
const attachmentResources = createLoopbackAttachmentResources({
  baseUrl: () => serverBaseUrl,
  authToken,
})
const bundle = await createDeliveryRuntime(model, database, {
  attachmentResources,
  attachmentDataSource: createFileAttachmentDataSource({
    root: attachmentRoot,
    attachmentResources,
  }),
  toolResolvers: [createPublishWorkspaceFilePreviewToolResolver({
    platformBaseUrl: platformApiUrl,
    authToken,
    isExplicitlyRequested: articleShareIntentGate.isExplicitlyRequested,
  })],
  loopHooks: articleShareIntentGate.loopHooks,
  globalMcp: { platformApiUrl, authToken, platformId },
})
const server = await startNexumServer({
  hostname: process.env.NEXUM_HOST ?? "127.0.0.1",
  port,
  authToken,
  runtime: bundle.runtime,
  persistence: bundle.persistence,
  attachmentRoot,
  skillRoot: process.env.NEXUM_SKILL_STORAGE_ROOT?.trim(),
  ...(attachmentMaxResourceBytes !== undefined
    ? { attachmentMaxFileBytes: attachmentMaxResourceBytes }
    : {}),
  ...(attachmentMaxChunkBytes !== undefined ? { attachmentMaxChunkBytes } : {}),
  corsOrigins: (process.env.NEXUM_CORS_ORIGINS ?? "http://localhost:5173")
    .split(",")
    .map((value) => value.trim())
    .filter(Boolean),
})
serverBaseUrl = server.url.origin

console.log(`Nexum Runtime listening at ${server.url.toString()} model=${bundle.modelId ?? "pending-spring-sync"} storage=postgres attachments=${attachmentRoot}`)

let closing = false
const close = async () => {
  if (closing) return
  closing = true
  await server.stop(true)
  await bundle.mcpSynchronizer?.close()
  await bundle.runtime.close()
  await bundle.persistence.close()
}
process.on("SIGINT", close)
process.on("SIGTERM", close)

function required(name: string): string {
  const value = process.env[name]
  if (!value?.trim()) {
    throw new Error(`${name} is required`)
  }
  return value.trim()
}

function optionalBootstrapModel(): RuntimeModel | undefined {
  const values = ["NEXUM_MODEL_ID", "NEXUM_MODEL_BASE_URL", "NEXUM_MODEL_NAME"]
    .map((name) => process.env[name]?.trim() ?? "")
  if (values.every((value) => value === "")) return undefined
  const [id, baseUrl, model] = values
  return {
    id: requiredValue("NEXUM_MODEL_ID", id),
    baseUrl: requiredValue("NEXUM_MODEL_BASE_URL", baseUrl),
    model: requiredValue("NEXUM_MODEL_NAME", model),
    ...(process.env.NEXUM_MODEL_API_KEY ? { apiKey: process.env.NEXUM_MODEL_API_KEY } : {}),
    ...(process.env.NEXUM_MODEL_CREDENTIAL_REF
      ? { credentialRef: process.env.NEXUM_MODEL_CREDENTIAL_REF }
      : {}),
  }
}

function databaseConfig(): RuntimeDatabaseConfig {
  return {
    databaseUrl: required("NEXUM_DATABASE_URL"),
    ...optionalPositiveInteger("NEXUM_DB_MAX_CONNECTIONS", "maxConnections"),
    ...optionalPositiveInteger("NEXUM_DB_CONNECT_TIMEOUT_MS", "connectTimeoutMs"),
    ...optionalPositiveInteger("NEXUM_DB_QUERY_TIMEOUT_MS", "queryTimeoutMs"),
    ...optionalPositiveInteger("NEXUM_DB_TRANSACTION_TIMEOUT_MS", "transactionTimeoutMs"),
    ...optionalPositiveInteger("NEXUM_DB_CLOSE_TIMEOUT_MS", "closeTimeoutMs"),
  }
}

function requiredValue(name: string, value: string): string {
  if (!value) throw new Error(`${name} is required when bootstrap model is configured`)
  return value
}

function parsePort(value: string): number {
  const port = Number(value)
  if (!Number.isInteger(port) || port < 0 || port > 65535) {
    throw new Error("NEXUM_PORT must be an integer between 0 and 65535")
  }
  return port
}

function optionalPositiveValue(name: string): number | undefined {
  const value = process.env[name]?.trim()
  if (!value) return undefined
  const parsed = Number(value)
  if (!Number.isInteger(parsed) || parsed <= 0) {
    throw new Error(`${name} must be a positive integer`)
  }
  return parsed
}

function optionalPositiveInteger<T extends keyof Omit<RuntimeDatabaseConfig, "databaseUrl">>(
  name: string,
  property: T,
): Partial<Pick<RuntimeDatabaseConfig, T>> {
  const value = process.env[name]?.trim()
  if (!value) return {}
  const parsed = Number(value)
  if (!Number.isInteger(parsed) || parsed <= 0) {
    throw new Error(`${name} must be a positive integer`)
  }
  return { [property]: parsed } as Partial<Pick<RuntimeDatabaseConfig, T>>
}

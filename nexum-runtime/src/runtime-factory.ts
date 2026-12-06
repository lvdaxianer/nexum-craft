import { createLocalRuntime, type NexumDefaultRuntime } from "nexum-ai/application"
import { createOpenAICompatibleModelPort } from "nexum-ai/integrations"
import { createPostgresPersistence, type PostgresPersistence } from "nexum-ai/persistence/postgres"
import { dirname, resolve } from "node:path"
import { fileURLToPath } from "node:url"

const pluginRoot = resolve(dirname(fileURLToPath(import.meta.url)), "../plugins")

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
}

export type RuntimeDatabaseConfig = {
  databaseUrl: string
  maxConnections?: number
  connectTimeoutMs?: number
  queryTimeoutMs?: number
  transactionTimeoutMs?: number
  closeTimeoutMs?: number
}

export async function createDeliveryRuntime(
  model: RuntimeModel | undefined,
  database: RuntimeDatabaseConfig,
): Promise<RuntimeBundle> {
  if (model && (!model.id.trim() || !model.baseUrl.trim() || !model.model.trim())) {
    throw new Error("NEXUM_MODEL_UNAVAILABLE")
  }
  if (!database.databaseUrl.trim()) {
    throw new Error("NEXUM_DATABASE_URL is required")
  }

  const persistence = await createPostgresPersistence(database)
  try {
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
        model: modelPort,
        modelConfig: persistence.modelConfig,
        pluginRoots: [pluginRoot],
      })
      return { runtime, persistence, modelId: resolved.id }
    }
    const runtime = createLocalRuntime({
      persistence,
      modelConfig: persistence.modelConfig,
      pluginRoots: [pluginRoot],
    })
    return { runtime, persistence }
  } catch (error) {
    await persistence.close()
    throw error
  }
}

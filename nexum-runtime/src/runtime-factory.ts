import { createLocalRuntime, type NexumDefaultRuntime } from "nexum-ai/application"
import { createOpenAICompatibleModelPort } from "nexum-ai/integrations"
import { createSqlitePersistence, type SqlitePersistence } from "nexum-ai/persistence/sqlite"

export type RuntimeModel = {
  id: string
  baseUrl: string
  model: string
  apiKey?: string
  credentialRef?: string
}

export type RuntimeBundle = {
  runtime: NexumDefaultRuntime
  persistence: SqlitePersistence
  modelId?: string
}

export async function createDeliveryRuntime(
  model: RuntimeModel | undefined,
  databasePath: string,
): Promise<RuntimeBundle> {
  if (model && (!model.id.trim() || !model.baseUrl.trim() || !model.model.trim())) {
    throw new Error("NEXUM_MODEL_UNAVAILABLE")
  }

  const persistence = await createSqlitePersistence({ databasePath })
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
      })
      return { runtime, persistence, modelId: resolved.id }
    }
    const runtime = createLocalRuntime({
      persistence,
      modelConfig: persistence.modelConfig,
    })
    return { runtime, persistence }
  } catch (error) {
    persistence.close()
    throw error
  }
}

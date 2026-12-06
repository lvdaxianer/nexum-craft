import { startNexumServer } from "nexum-ai/server"
import { createDeliveryRuntime, type RuntimeDatabaseConfig, type RuntimeModel } from "./runtime-factory"

const model = optionalBootstrapModel()

const port = parsePort(required("NEXUM_PORT"))
const authToken = required("NEXUM_AUTH_TOKEN")
const database = databaseConfig()
const bundle = await createDeliveryRuntime(model, database)
const server = await startNexumServer({
  hostname: process.env.NEXUM_HOST ?? "127.0.0.1",
  port,
  authToken,
  runtime: bundle.runtime,
  persistence: bundle.persistence,
  corsOrigins: (process.env.NEXUM_CORS_ORIGINS ?? "http://localhost:5173")
    .split(",")
    .map((value) => value.trim())
    .filter(Boolean),
})

console.log(`Nexum Runtime listening at ${server.url.toString()} model=${bundle.modelId ?? "pending-spring-sync"} storage=postgres`)

const close = async () => {
  await server.stop(true)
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

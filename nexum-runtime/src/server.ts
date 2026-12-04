import { startNexumServer } from "nexum-ai/server"
import { access, constants, mkdir } from "node:fs/promises"
import { dirname, resolve } from "node:path"
import { createDeliveryRuntime, type RuntimeModel } from "./runtime-factory"

const model: RuntimeModel = {
  id: required("NEXUM_MODEL_ID"),
  baseUrl: required("NEXUM_MODEL_BASE_URL"),
  model: required("NEXUM_MODEL_NAME"),
  ...(process.env.NEXUM_MODEL_API_KEY ? { apiKey: process.env.NEXUM_MODEL_API_KEY } : {}),
  ...(process.env.NEXUM_MODEL_CREDENTIAL_REF
    ? { credentialRef: process.env.NEXUM_MODEL_CREDENTIAL_REF }
    : {}),
}

const databasePath = process.env.NEXUM_SQLITE_PATH ?? "./.nexum/nexum.sqlite"
const port = parsePort(process.env.NEXUM_PORT ?? "4317")
const authToken = required("NEXUM_AUTH_TOKEN")
await validateStorage(databasePath)
const bundle = await createDeliveryRuntime(model, databasePath)
const server = await startNexumServer({
  hostname: process.env.NEXUM_HOST ?? "127.0.0.1",
  port,
  authToken,
  runtime: bundle.runtime,
  persistence: bundle.persistence,
  databasePath,
  corsOrigins: (process.env.NEXUM_CORS_ORIGINS ?? "http://localhost:5173")
    .split(",")
    .map((value) => value.trim())
    .filter(Boolean),
})

console.log(`Nexum Runtime listening at ${server.url.toString()} model=${bundle.modelId} sqlite=${databasePath}`)

const close = async () => {
  await server.stop(true)
  await bundle.runtime.close()
  bundle.persistence.close()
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

function parsePort(value: string): number {
  const port = Number(value)
  if (!Number.isInteger(port) || port < 0 || port > 65535) {
    throw new Error("NEXUM_PORT must be an integer between 0 and 65535")
  }
  return port
}

async function validateStorage(path: string): Promise<void> {
  if (path === ":memory:") return
  const parent = dirname(resolve(path))
  await mkdir(parent, { recursive: true })
  try {
    await access(parent, constants.R_OK | constants.W_OK)
  } catch {
    throw new Error(`NEXUM_SQLITE_PATH is not readable and writable: ${parent}`)
  }
}

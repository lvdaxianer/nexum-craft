import { describe, expect, test } from "bun:test"
import { join } from "node:path"

describe("Nexum Runtime startup contract", () => {
  test("fails fast when the service token is missing", async () => {
    const result = await startWith({ NEXUM_PORT: "0" })

    expect(result.code).not.toBe(0)
    expect(result.output).toContain("NEXUM_AUTH_TOKEN is required")
  })

  test("fails fast when the service port is missing", async () => {
    const result = await startWith({ NEXUM_AUTH_TOKEN: "test-token" })

    expect(result.code).not.toBe(0)
    expect(result.output).toContain("NEXUM_PORT is required")
  })

  test("fails fast when an attachment size limit is not a positive integer", async () => {
    const result = await startWith({
      NEXUM_AUTH_TOKEN: "test-token",
      NEXUM_PORT: "0",
      NEXUM_DATABASE_URL: "postgresql://127.0.0.1:5432/unused",
      NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES: "0",
    })

    expect(result.code).not.toBe(0)
    expect(result.output).toContain("NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES must be a positive integer")
  })

  test("fails fast when the PostgreSQL URL is missing", async () => {
    const result = await startWith({
      NEXUM_AUTH_TOKEN: "test-token",
      NEXUM_PORT: "0",
    })

    expect(result.code).not.toBe(0)
    expect(result.output).toContain("NEXUM_DATABASE_URL is required")
  })

  test("fails fast when the Runtime database differs from the platform database", async () => {
    const result = await startWith({
      NEXUM_AUTH_TOKEN: "test-token",
      NEXUM_PORT: "0",
      NEXUM_DATABASE_URL: "postgresql://nexum:runtime-secret@127.0.0.1:5432/nexum_runtime",
      NEXUM_PLATFORM_DATABASE_URL: "jdbc:postgresql://127.0.0.1:5432/nexum_craft_backend",
    })

    expect(result.code).not.toBe(0)
    expect(result.output).toContain("NEXUM_DATABASE_URL 与平台数据库不一致")
    expect(result.output).not.toContain("runtime-secret")
  })
})

async function startWith(overrides: Record<string, string>): Promise<{ code: number; output: string }> {
  const environment = { ...process.env }
  for (const name of [
    "NEXUM_AUTH_TOKEN",
    "NEXUM_PLATFORM_ID",
    "NEXUM_PORT",
    "NEXUM_DATABASE_URL",
    "NEXUM_PLATFORM_DATABASE_URL",
    "NEXUM_DB_MAX_CONNECTIONS",
    "NEXUM_DB_CONNECT_TIMEOUT_MS",
    "NEXUM_DB_QUERY_TIMEOUT_MS",
    "NEXUM_DB_TRANSACTION_TIMEOUT_MS",
    "NEXUM_DB_CLOSE_TIMEOUT_MS",
    "NEXUM_MODEL_ID",
    "NEXUM_MODEL_BASE_URL",
    "NEXUM_MODEL_NAME",
    "NEXUM_ATTACHMENT_ROOT",
    "NEXUM_RUNTIME_ROOT",
    "NEXUM_ATTACHMENT_MAX_RESOURCE_BYTES",
    "NEXUM_ATTACHMENT_MAX_CHUNK_BYTES",
  ]) {
    delete environment[name]
  }
  Object.assign(environment, overrides)
  const runtimeProcess = Bun.spawn(["bun", "run", "src/server.ts"], {
    cwd: join(import.meta.dir, ".."),
    env: environment,
    stdout: "pipe",
    stderr: "pipe",
  })
  const output = await Promise.all([
    new Response(runtimeProcess.stdout).text(),
    new Response(runtimeProcess.stderr).text(),
    runtimeProcess.exited,
  ])
  return { code: output[2], output: `${output[0]}\n${output[1]}` }
}

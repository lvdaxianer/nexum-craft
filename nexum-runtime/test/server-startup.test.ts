import { describe, expect, test } from "bun:test"
import { mkdtemp, rm, writeFile } from "node:fs/promises"
import { join } from "node:path"
import { tmpdir } from "node:os"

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

  test("fails fast when the SQLite parent is not a directory", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-runtime-startup-"))
    const blocked = join(directory, "blocked")
    await writeFile(blocked, "not-a-directory")

    const result = await startWith({
      NEXUM_AUTH_TOKEN: "test-token",
      NEXUM_PORT: "0",
      NEXUM_SQLITE_PATH: join(blocked, "nexum.sqlite"),
    })

    expect(result.code).not.toBe(0)
    expect(result.output).toContain("NEXUM_SQLITE_PATH")
    await rm(directory, { recursive: true, force: true })
  })
})

async function startWith(overrides: Record<string, string>): Promise<{ code: number; output: string }> {
  const environment = { ...process.env }
  for (const name of ["NEXUM_AUTH_TOKEN", "NEXUM_PORT", "NEXUM_SQLITE_PATH", "NEXUM_MODEL_ID", "NEXUM_MODEL_BASE_URL", "NEXUM_MODEL_NAME"]) {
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

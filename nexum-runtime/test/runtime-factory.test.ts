import { describe, expect, test } from "bun:test"
import { mkdtemp, rm } from "node:fs/promises"
import { tmpdir } from "node:os"
import { join } from "node:path"
import { createPostgresPersistence } from "nexum-ai/persistence/postgres"
import { createDeliveryRuntime, type RuntimeDatabaseConfig } from "../src/runtime-factory"

const testDatabaseUrl = process.env.NEXUM_TEST_DATABASE_URL?.trim()
const postgresTest = testDatabaseUrl ? test : test.skip

function databaseConfig(): RuntimeDatabaseConfig {
  if (!testDatabaseUrl) throw new Error("NEXUM_TEST_DATABASE_URL is required")
  return { databaseUrl: testDatabaseUrl }
}

describe("delivery Nexum runtime factory", () => {
  test("rejects an unavailable model before runtime creation", async () => {
    await expect(createDeliveryRuntime({ id: "", baseUrl: "", model: "" }, { databaseUrl: "" })).rejects.toThrow(
      "NEXUM_MODEL_UNAVAILABLE",
    )
  })

  test("rejects a missing PostgreSQL URL before opening the runtime", async () => {
    await expect(createDeliveryRuntime(undefined, { databaseUrl: "" })).rejects.toThrow(
      "NEXUM_DATABASE_URL is required",
    )
  })

  postgresTest("binds a selected model while creating a PostgreSQL runtime", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-runtime-"))
    const bundle = await createDeliveryRuntime(
      {
        id: "poc-model",
        baseUrl: "http://127.0.0.1:9999/v1",
        model: "poc-model",
      },
      databaseConfig(),
    )
    expect(bundle.modelId).toBe("poc-model")
    expect((await bundle.persistence.modelConfig.getById("poc-model"))?.model).toBe("poc-model")
    await bundle.runtime.close()
    await bundle.persistence.close()
    await rm(directory, { recursive: true, force: true })
  })

  postgresTest("starts without a bootstrap model for Spring controlled model sync", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-runtime-empty-"))
    const bundle = await createDeliveryRuntime(undefined, databaseConfig())

    expect(bundle.modelId).toBeUndefined()
    await bundle.runtime.close()
    await bundle.persistence.close()
    await rm(directory, { recursive: true, force: true })
  })

  postgresTest("recovers a session after reopening the same PostgreSQL database", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-recovery-"))
    const model = {
      id: "poc-model",
      baseUrl: "http://127.0.0.1:9999/v1",
      model: "poc-model",
    }

    const first = await createDeliveryRuntime(model, databaseConfig())
    const eventID = `recovery-event-${crypto.randomUUID()}`
    const session = await first.runtime.sessions.create({
      directory,
      name: "恢复测试",
      mode: "build",
    })
    await first.persistence.messageStore.save(session.sessionID, [{ role: "user", content: "重启后继续" }])
    await first.persistence.eventHub.publish({
      eventID,
      type: "session.created",
      sessionID: session.sessionID,
      sequence: 1,
    })
    await first.runtime.close()
    await first.persistence.close()

    const second = await createDeliveryRuntime(model, databaseConfig())
    await expect(second.runtime.sessions.get(session.sessionID)).resolves.toMatchObject({
      sessionID: session.sessionID,
      name: "恢复测试",
    })
    await expect(second.persistence.messageStore.load(session.sessionID)).resolves.toEqual([
      { role: "user", content: "重启后继续" },
    ])
    await second.persistence.eventHub.ready?.()
    expect(second.persistence.eventHub.lastSequence(session.sessionID)).toBe(1)
    const replay = second.persistence.eventHub.subscribe(session.sessionID, { afterSequence: 0 })
    const iterator = replay[Symbol.asyncIterator]()
    await expect(iterator.next()).resolves.toMatchObject({
      value: { eventID, sequence: 1 },
      done: false,
    })
    await iterator.return?.()
    await second.persistence.sessionStore.delete(session.sessionID)
    await second.runtime.close()
    await second.persistence.close()
    await rm(directory, { recursive: true, force: true })
  })

  postgresTest("lets model discover attachment IDs and search file-space after Spring model sync", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-attachment-tools-"))
    const requestedToolNames: string[][] = []
    const toolResultContents: string[] = []
    const searchInputs: Array<{ sessionID: string; attachmentID: string; query: string }> = []
    const modelServer = Bun.serve({
      hostname: "127.0.0.1",
      port: 0,
      async fetch(request) {
        const body = await request.json() as {
          tools?: Array<{ function?: { name?: string }; name?: string }>
          messages?: Array<{ role?: string; content?: unknown }>
        }
        requestedToolNames.push((body.tools ?? []).map((tool) => tool.function?.name ?? tool.name ?? ""))
        for (const message of body.messages ?? []) {
          if (message.role === "tool") toolResultContents.push(String(message.content))
        }
        const step = requestedToolNames.length
        const toolCalls = step === 1
          ? [{ id: "call_list", type: "function", function: { name: "attachment_list", arguments: "{}" } }]
          : step === 2
            ? [{ id: "call_search", type: "function", function: { name: "attachment_search", arguments: JSON.stringify({ attachmentID: "att_xlsx", query: "指标" }) } }]
            : undefined
        return Response.json({
          id: `chatcmpl-test-${step}`,
          object: "chat.completion",
          created: 1,
          choices: [{
            index: 0,
            message: toolCalls
              ? { role: "assistant", content: null, tool_calls: toolCalls }
              : { role: "assistant", content: "附件讲的是指标口径" },
            finish_reason: toolCalls ? "tool_calls" : "stop",
          }],
        })
      },
    })
    const preClean = await createPostgresPersistence(databaseConfig())
    for (const rule of await preClean.permissionPolicyStore.list()) {
      await preClean.permissionPolicyStore.remove(rule.id)
    }
    await preClean.close()

    const bundle = await createDeliveryRuntime(undefined, databaseConfig(), {
      attachmentResources: {
        search: async (input) => {
          searchInputs.push({ sessionID: input.sessionID, attachmentID: input.attachmentID, query: input.query })
          return [{ attachmentID: input.attachmentID, path: "指标.xlsx#表1", content: "B1=指标口径说明", score: 5 }]
        },
        read: async () => { throw new Error("unexpected read") },
      },
      attachmentDataSource: {
        list: async () => [{ attachmentID: "att_xlsx", name: "指标.xlsx", mime: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", sizeBytes: 200, status: "ready" }],
        status: async () => undefined,
        search: async () => [],
        read: async () => { throw new Error("unexpected dataSource read") },
      },
    })
    try {
      await bundle.persistence.modelConfig.upsert({
        id: "spring-synced-model",
        kind: "llm",
        capabilities: ["text", "streaming", "tool_calling"],
        baseUrl: modelServer.url.origin,
        model: "spring-synced-model",
        credential: "test-key",
      })
      await bundle.persistence.modelConfig.setDefault?.("spring-synced-model")
      const modelSnapshot = await bundle.runtime.modelSnapshotPort.capture("spring-synced-model")
      if (!modelSnapshot) throw new Error("expected synced model snapshot")
      const session = await bundle.runtime.sessions.create({
        directory,
        name: "附件工具测试",
        mode: "build",
        modelSnapshot,
        modelBindings: { llm: modelSnapshot },
      })
      let timer: ReturnType<typeof setTimeout> | undefined
      try {
        await Promise.race([
          bundle.runtime.prompt({
            sessionID: session.sessionID,
            text: "这个文件是干啥的",
            attachmentResources: [{
              attachmentID: "att_xlsx",
              name: "指标.xlsx",
              mime: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
              sizeBytes: 200,
              status: "ready",
            }],
          }),
          new Promise<never>((_, reject) => {
            timer = setTimeout(() => reject(new Error("prompt blocked on attachment permission approval")), 8_000)
          }),
        ])
      } finally {
        if (timer) clearTimeout(timer)
      }

      expect(requestedToolNames[0]).toContain("attachment_search")
      expect(requestedToolNames[0]).toContain("attachment_read")
      expect(requestedToolNames[0]).toContain("attachment_list")
      expect(toolResultContents.some((content) => content.includes("att_xlsx"))).toBe(true)
      expect(searchInputs).toEqual([{ sessionID: session.sessionID, attachmentID: "att_xlsx", query: "指标" }])
      expect(toolResultContents.some((content) => content.includes("B1=指标口径说明"))).toBe(true)
      expect(await bundle.persistence.messageStore.load(session.sessionID)).toEqual(
        expect.arrayContaining([expect.objectContaining({ role: "assistant", content: "附件讲的是指标口径" })]),
      )
    } finally {
      await bundle.runtime.orchestrationRecovery.catch(() => [])
      await bundle.runtime.close()
      await bundle.persistence.close()
      modelServer.stop(true)
      await rm(directory, { recursive: true, force: true })
    }
  }, 30_000)
})

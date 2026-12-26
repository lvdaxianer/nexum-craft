import { describe, expect, test } from "bun:test"
import { mkdtemp, rm } from "node:fs/promises"
import { tmpdir } from "node:os"
import { join } from "node:path"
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

  postgresTest("exposes attachment tools to the model after Spring model sync without bootstrap model", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-attachment-tools-"))
    const requestedToolNames: string[][] = []
    const modelServer = Bun.serve({
      hostname: "127.0.0.1",
      port: 0,
      async fetch(request) {
        const body = await request.json() as { tools?: Array<{ function?: { name?: string }; name?: string }> }
        requestedToolNames.push((body.tools ?? []).map((tool) => tool.function?.name ?? tool.name ?? ""))
        return Response.json({
          id: "chatcmpl-test",
          object: "chat.completion",
          created: 1,
          choices: [{ index: 0, message: { role: "assistant", content: "已完成" }, finish_reason: "stop" }],
        })
      },
    })
    const bundle = await createDeliveryRuntime(undefined, databaseConfig(), {
      attachmentResources: {
        search: async () => [],
        read: async () => { throw new Error("unexpected read") },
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
      await bundle.runtime.prompt({ sessionID: session.sessionID, text: "这个文件是干啥的" })

      expect(requestedToolNames.length).toBeGreaterThan(0)
      expect(requestedToolNames[0]).toContain("attachment_search")
      expect(requestedToolNames[0]).toContain("attachment_read")
    } finally {
      await bundle.runtime.orchestrationRecovery.catch(() => [])
      await bundle.runtime.close()
      await bundle.persistence.close()
      modelServer.stop(true)
      await rm(directory, { recursive: true, force: true })
    }
  })
})

import { describe, expect, test } from "bun:test"
import { mkdtemp, rm } from "node:fs/promises"
import { tmpdir } from "node:os"
import { join } from "node:path"
import { createDeliveryRuntime } from "../src/runtime-factory"

describe("delivery Nexum runtime factory", () => {
  test("rejects an unavailable model before runtime creation", async () => {
    await expect(createDeliveryRuntime({ id: "", baseUrl: "", model: "" }, ":memory:")).rejects.toThrow(
      "NEXUM_MODEL_UNAVAILABLE",
    )
  })

  test("binds a selected model while creating a persistent runtime", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-runtime-"))
    const bundle = await createDeliveryRuntime(
      {
        id: "poc-model",
        baseUrl: "http://127.0.0.1:9999/v1",
        model: "poc-model",
      },
      join(directory, "nexum.sqlite"),
    )
    expect(bundle.modelId).toBe("poc-model")
    expect((await bundle.persistence.modelConfig.getById("poc-model"))?.model).toBe("poc-model")
    await bundle.runtime.close()
    bundle.persistence.close()
    await rm(directory, { recursive: true, force: true })
  })

  test("starts without a bootstrap model for Spring controlled model sync", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-runtime-empty-"))
    const bundle = await createDeliveryRuntime(undefined, join(directory, "nexum.sqlite"))

    expect(bundle.modelId).toBeUndefined()
    await bundle.runtime.close()
    bundle.persistence.close()
    await rm(directory, { recursive: true, force: true })
  })

  test("recovers a session after reopening the same SQLite database", async () => {
    const directory = await mkdtemp(join(tmpdir(), "nexum-craft-recovery-"))
    const databasePath = join(directory, "nexum.sqlite")
    const model = {
      id: "poc-model",
      baseUrl: "http://127.0.0.1:9999/v1",
      model: "poc-model",
    }

    const first = await createDeliveryRuntime(model, databasePath)
    const session = await first.runtime.sessions.create({
      directory,
      name: "恢复测试",
      mode: "build",
    })
    await first.persistence.messageStore.save(session.sessionID, [{ role: "user", content: "重启后继续" }])
    await first.persistence.eventHub.publish({
      eventID: "recovery-event-1",
      type: "session.created",
      sessionID: session.sessionID,
      sequence: 1,
    })
    await first.runtime.close()
    first.persistence.close()

    const second = await createDeliveryRuntime(model, databasePath)
    await expect(second.runtime.sessions.get(session.sessionID)).resolves.toMatchObject({
      sessionID: session.sessionID,
      name: "恢复测试",
    })
    await expect(second.persistence.messageStore.load(session.sessionID)).resolves.toEqual([
      { role: "user", content: "重启后继续" },
    ])
    expect(second.persistence.eventHub.lastSequence(session.sessionID)).toBe(1)
    const replay = second.persistence.eventHub.subscribe(session.sessionID, { afterSequence: 0 })
    const iterator = replay[Symbol.asyncIterator]()
    await expect(iterator.next()).resolves.toMatchObject({
      value: { eventID: "recovery-event-1", sequence: 1 },
      done: false,
    })
    await iterator.return?.()
    await second.runtime.close()
    second.persistence.close()
    await rm(directory, { recursive: true, force: true })
  })
})

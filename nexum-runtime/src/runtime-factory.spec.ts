import { describe, expect, test } from "bun:test"
import { createDeliveryPluginRegistry } from "./runtime-factory"

describe("delivery plugin registry", () => {
  test("discovers the local token usage plugin and built-in requirement orchestration", async () => {
    const registry = createDeliveryPluginRegistry()

    expect(await registry.get("token-usage")).toBeDefined()
    expect(await registry.get("requirement-orchestration")).toBeDefined()
  })
})

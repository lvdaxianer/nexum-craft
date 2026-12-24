import { describe, expect, test } from "bun:test"
import { createDeliveryPluginRegistry, DELIVERY_AUTOMATIC_PLUGIN_IDS } from "./runtime-factory"

describe("delivery plugin registry", () => {
  test("discovers the local token usage plugin and built-in requirement orchestration", async () => {
    const registry = createDeliveryPluginRegistry()

    expect(await registry.get("token-usage")).toBeDefined()
    expect(await registry.get("requirement-orchestration")).toBeDefined()
  })

  test("marks platform-owned token usage as an automatic plugin", () => {
    expect(DELIVERY_AUTOMATIC_PLUGIN_IDS).toContain("token-usage")
  })
})

import { readFileSync } from "node:fs"
import { describe, expect, test } from "bun:test"

const packageJson = JSON.parse(
  readFileSync(new URL("../package.json", import.meta.url), "utf8"),
) as { dependencies?: Record<string, string> }

describe("runtime dependency versions", () => {
  test("pins nexum-ai to exact 1.3.0", () => {
    expect(packageJson.dependencies?.["nexum-ai"]).toBe("1.3.0")
  })
})

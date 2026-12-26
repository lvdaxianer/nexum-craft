import { describe, expect, test } from "bun:test"
import { ensureAttachmentReadPolicy } from "../src/attachment-policy"

describe("attachment read policy", () => {
  test("idempotently adds global allow rules for read-only attachment actions", async () => {
    const rules: Array<{ id: string; action: string; resource: string; effect: string; scope?: string }> = []
    const store = {
      list: async () => rules,
      add: async (input: { action: string; resource: string; effect: string; scope?: string }) => {
        const rule = { id: `r${rules.length + 1}`, ...input }
        rules.push(rule)
        return rule
      },
    }

    await ensureAttachmentReadPolicy(store)
    await ensureAttachmentReadPolicy(store)

    const allows = rules.filter((rule) => rule.effect === "allow" && rule.scope === "global")
    expect(allows).toHaveLength(4)
    expect(allows.map((rule) => rule.action).sort()).toEqual([
      "attachment.query",
      "attachment.read",
      "attachment.search",
      "attachment_list",
    ])
    for (const rule of allows) {
      expect(rule.resource).toBe("attachment*")
    }
  })
})

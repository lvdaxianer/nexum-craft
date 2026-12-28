import { describe, expect, test } from "bun:test"
import { createArticleShareIntentGate } from "./article-share-intent"
import { createPublishWorkspaceFilePreviewToolResolver } from "./article-share-tool"

describe("article share explicit intent gate", () => {
  test("keeps the publish tool hidden for ordinary preview and writing prompts", async () => {
    const gate = createArticleShareIntentGate()
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      isExplicitlyRequested: gate.isExplicitlyRequested,
      fetchImpl: async () => new Response("{}", { status: 200 }),
    })

    await gate.loopHooks.run({ phase: "prompt.received", sessionID: "session-1", text: "请预览刚生成的文章" })
    expect(await resolver.resolve({ sessionID: "session-1", attachments: [] })).toEqual([])

    await gate.loopHooks.run({ phase: "prompt.received", sessionID: "session-1", text: "请把文章保存到磁盘" })
    expect(await resolver.resolve({ sessionID: "session-1", attachments: [] })).toEqual([])
  })

  test("exposes the tool only for a positive share request", async () => {
    const gate = createArticleShareIntentGate()
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      isExplicitlyRequested: gate.isExplicitlyRequested,
      fetchImpl: async () => new Response("{}", { status: 200 }),
    })

    await gate.loopHooks.run({ phase: "prompt.prepared", sessionID: "session-2", text: "请分享这篇文章，生成一个链接发给同事" })

    expect(await resolver.resolve({ sessionID: "session-2", attachments: [] })).toHaveLength(1)
  })

  test("does not treat a negated share phrase as authorization", async () => {
    const gate = createArticleShareIntentGate()
    const resolver = createPublishWorkspaceFilePreviewToolResolver({
      platformBaseUrl: "http://platform.internal",
      authToken: "runtime-token",
      isExplicitlyRequested: gate.isExplicitlyRequested,
      fetchImpl: async () => new Response("{}", { status: 200 }),
    })

    await gate.loopHooks.run({ phase: "prompt.received", sessionID: "session-3", text: "不要公开这篇文章，只在本地预览" })

    expect(await resolver.resolve({ sessionID: "session-3", attachments: [] })).toEqual([])
  })
})

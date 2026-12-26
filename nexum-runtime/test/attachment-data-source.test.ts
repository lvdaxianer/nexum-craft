import { afterEach, describe, expect, test } from "bun:test"
import { mkdir, mkdtemp, rm, writeFile } from "node:fs/promises"
import { tmpdir } from "node:os"
import { join } from "node:path"
import { createFileAttachmentDataSource } from "../src/attachment-data-source"

describe("file attachment data source", () => {
  let root = ""

  afterEach(async () => {
    if (root) await rm(root, { recursive: true, force: true })
    root = ""
  })

  async function writeManifest(sessionID: string, attachmentID: string, overrides: Record<string, unknown>) {
    const dir = join(root, sessionID, attachmentID)
    await mkdir(dir, { recursive: true })
    await writeFile(join(dir, "manifest.json"), JSON.stringify({
      attachmentID,
      name: `${attachmentID}.zip`,
      mime: "application/zip",
      sizeBytes: 100,
      status: "ready",
      summary: "包含说明",
      expiresAt: new Date(Date.now() + 60_000).toISOString(),
      ...overrides,
    }))
  }

  test("lists ready non-expired manifests and reads one attachment status", async () => {
    root = await mkdtemp(join(tmpdir(), "nexum-attachment-source-"))
    await writeManifest("s1", "att_ready", {})
    await writeManifest("s1", "att_uploading", { status: "uploading" })
    await writeManifest("s1", "att_expired", { expiresAt: new Date(Date.now() - 1_000).toISOString() })
    const otherDir = join(root, "s1", "att_empty_dir")
    await mkdir(otherDir, { recursive: true })

    const source = createFileAttachmentDataSource({
      root,
      attachmentResources: {
        search: async () => [],
        read: async () => { throw new Error("unused") },
      },
    })

    const listed = await source.list({ sessionID: "s1" })
    expect(listed).toEqual([{
      attachmentID: "att_ready",
      name: "att_ready.zip",
      mime: "application/zip",
      sizeBytes: 100,
      status: "ready",
      summary: "包含说明",
    }])

    await expect(source.status({ sessionID: "s1", attachmentID: "att_ready" })).resolves.toMatchObject({
      attachmentID: "att_ready",
      status: "ready",
    })
    await expect(source.status({ sessionID: "s1", attachmentID: "att_missing" })).resolves.toBeUndefined()
    await expect(source.status({ sessionID: "s1", attachmentID: "../escape" })).resolves.toBeUndefined()
    await expect(source.list({ sessionID: "../escape" })).resolves.toEqual([])
  })
})

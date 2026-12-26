import { readdir, readFile } from "node:fs/promises"
import { join } from "node:path"
import type { NexumAttachmentResourcePort } from "nexum-ai/core"
import type { AttachmentDataSourcePort, AttachmentResource } from "nexum-ai/function-calling/ports"

type AttachmentManifest = {
  attachmentID: string
  name: string
  mime: string
  sizeBytes: number
  status: string
  summary?: string
  expiresAt?: string
}

const SAFE_ID = /^[A-Za-z0-9][A-Za-z0-9_-]*$/

export function createFileAttachmentDataSource(options: {
  root: string
  attachmentResources: NexumAttachmentResourcePort
}): AttachmentDataSourcePort {
  const toResource = (manifest: AttachmentManifest): AttachmentResource => ({
    attachmentID: manifest.attachmentID,
    name: manifest.name,
    mime: manifest.mime,
    sizeBytes: manifest.sizeBytes,
    status: manifest.status,
    ...(manifest.summary !== undefined ? { summary: manifest.summary } : {}),
  })

  const readManifest = async (sessionID: string, attachmentID: string): Promise<AttachmentManifest | undefined> => {
    if (!SAFE_ID.test(sessionID) || !SAFE_ID.test(attachmentID)) return undefined
    try {
      const parsed = JSON.parse(
        await readFile(join(options.root, sessionID, attachmentID, "manifest.json"), "utf8"),
      ) as Partial<AttachmentManifest>
      if (
        typeof parsed.attachmentID !== "string" ||
        typeof parsed.name !== "string" ||
        typeof parsed.mime !== "string" ||
        typeof parsed.sizeBytes !== "number" ||
        typeof parsed.status !== "string"
      ) {
        return undefined
      }
      return parsed as AttachmentManifest
    } catch {
      return undefined
    }
  }

  return {
    async list({ sessionID }) {
      if (!SAFE_ID.test(sessionID)) return []
      let entries
      try {
        entries = await readdir(join(options.root, sessionID), { withFileTypes: true })
      } catch {
        return []
      }
      const resources: AttachmentResource[] = []
      for (const entry of entries) {
        if (!entry.isDirectory() || !SAFE_ID.test(entry.name)) continue
        const manifest = await readManifest(sessionID, entry.name)
        if (!manifest || manifest.status !== "ready") continue
        if (manifest.expiresAt && Date.parse(manifest.expiresAt) <= Date.now()) continue
        resources.push(toResource(manifest))
      }
      return resources.sort((left, right) => left.attachmentID.localeCompare(right.attachmentID))
    },

    async status({ sessionID, attachmentID }) {
      const manifest = await readManifest(sessionID, attachmentID)
      return manifest ? toResource(manifest) : undefined
    },

    async search({ sessionID, query, limit }) {
      const ready = await this.list({ sessionID })
      const batches = await Promise.all(ready.map((resource) =>
        options.attachmentResources.search({ sessionID, attachmentID: resource.attachmentID, query, limit })
      ))
      return batches
        .flat()
        .sort((left, right) => right.score - left.score)
        .slice(0, limit)
        .map((item) => ({ attachmentID: item.attachmentID, locator: item.path, snippet: item.content }))
    },

    // 宿主内置 attachment_read 优先于 Resolver 同名工具，该回调不会被运行时调用。
    async read() {
      throw new Error("ATTACHMENT_READ_HANDLED_BY_HOST_BUILTIN_TOOL")
    },
  }
}

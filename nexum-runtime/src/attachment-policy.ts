type PolicyRule = { readonly action: string; readonly effect: string; readonly scope?: string }
type PolicyStore = {
  readonly list: () => Promise<readonly PolicyRule[]>
  readonly add: (input: { action: string; resource: string; effect: string; scope: string }) => Promise<unknown>
}

const READ_ONLY_ATTACHMENT_ACTIONS = ["attachment_list", "attachment.query", "attachment.search", "attachment.read"] as const

export async function ensureAttachmentReadPolicy(store: PolicyStore): Promise<void> {
  const existing = await store.list()
  for (const action of READ_ONLY_ATTACHMENT_ACTIONS) {
    const found = existing.some((rule) =>
      rule.scope === "global" && rule.effect === "allow" && rule.action === action
    )
    if (!found) {
      await store.add({ action, resource: "attachment*", effect: "allow", scope: "global" })
    }
  }
}

import type { NexumLoopHookPort } from "nexum-ai/core"

const POSITIVE_INTENT = /(分享|共享|公开|发给|分享出去|生成(?:一个)?(?:公开|分享)?(?:链接|地址)|发布(?:文章|预览|链接)|\b(?:share|publish|make\s+public|generate\s+(?:a\s+)?(?:share\s+)?link|send\s+.+\s+link)\b)/iu
const NEGATED_INTENT = /(?:不要|别|勿|不需要|无需|暂时不|不用).{0,16}(?:分享|共享|公开|发给|链接|地址|\bshare\b|\bpublish\b)/iu
const MAX_TRACKED_SESSIONS = 10_000

/** 将当前用户 Prompt 的明确分享意图转换为 Runtime 工具目录门禁。 */
export function createArticleShareIntentGate(): {
  isExplicitlyRequested: (sessionID: string) => boolean
  loopHooks: NexumLoopHookPort
} {
  const decisions = new Map<string, boolean>()
  return {
    isExplicitlyRequested: (sessionID) => decisions.get(sessionID) === true,
    loopHooks: {
      run: async (input) => {
        if ((input.phase === "prompt.received" || input.phase === "prompt.prepared") && input.text !== undefined) {
          decisions.set(input.sessionID, isExplicitShareIntent(input.text))
          if (decisions.size > MAX_TRACKED_SESSIONS) decisions.delete(decisions.keys().next().value as string)
        }
        return undefined
      },
    },
  }
}

export function isExplicitShareIntent(text: string): boolean {
  const normalized = text.trim()
  return normalized.length > 0 && !NEGATED_INTENT.test(normalized) && POSITIVE_INTENT.test(normalized)
}

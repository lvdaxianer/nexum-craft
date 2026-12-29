import {
  createQuickSessionNexumAdapter,
  createSessionNexumAdapter,
  getSessionBindingRequest,
} from '@/modules/session/api'
import { useSessionMonitorStore } from './monitor.store'
import {
  createSessionProgressHub,
  type HubConnectionResolver,
  type HubTargetConnection,
  type SessionProgressHub,
} from './progress-hub'
import type { NexumEvent } from 'nexum-ai/chat-surface'
import type { SessionMonitorItem } from './types'
import { WORKSPACE_BINDING_CACHE_TTL_MS } from './constants'

let sharedHub: SessionProgressHub | undefined
let sessionEventListener: ((key: string, event: NexumEvent) => void) | undefined
const bindingSessionCache = new Map<string, { sessionId: string; expiresAt: number }>()

/**
 * 返回跨路由共享的进度订阅 Hub 单例；仅在抽屉或卡片模块调用时创建。
 *
 * @returns 全局进度订阅 Hub
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function getSessionProgressHub(): SessionProgressHub {
  if (!sharedHub) {
    sharedHub = createSessionProgressHub({
      resolveConnection: resolveBackgroundConnection,
      onPatch: (key, patch) => { useSessionMonitorStore().applyProgressPatch(key, patch) },
      requestSnapshotRefresh: () => { void useSessionMonitorStore().refreshCoalesced() },
      onSessionEvent: (key, event) => { sessionEventListener?.(key, event) },
    })
  }
  return sharedHub
}

/**
 * 注册或注销共享进度 Hub 的原始会话事件旁路监听器（供授权确认通知控制器使用）。
 *
 * @param listener 事件监听器或 null 注销
 * @returns 无返回值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function setProgressHubSessionEventListener(
  listener: ((key: string, event: NexumEvent) => void) | null,
): void {
  sessionEventListener = listener ?? undefined
}

/**
 * 销毁共享进度 Hub 并清理所有后台 SSE 与旁路监听器（登出或布局卸载时调用）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
export function resetSessionProgressHub(): void {
  sharedHub?.dispose()
  sharedHub = undefined
  sessionEventListener = undefined
  bindingSessionCache.clear()
}

/**
 * 为后台监控会话解析聊天 adapter 与订阅路径所需会话 ID。
 * 工作区会话桥接要求路径带 Runtime sessionId；快速会话桥接允许平台 ID 自动映射 Runtime ID。
 *
 * @param item 监控项
 * @returns 连接信息或 undefined（缺少必要标识时）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
const resolveBackgroundConnection: HubConnectionResolver = resolveConnection

/**
 * 解析后台会话适配器与订阅路径 ID（工作区先取绑定 Runtime ID，快速会话用平台 ID）。
 *
 * @param item 监控项
 * @returns 连接信息 Promise（缺标识时 undefined）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
async function resolveConnection(item: SessionMonitorItem): Promise<HubTargetConnection | undefined> {
  if (item.kind === 'WORKSPACE' && item.workspaceId) {
    // 工作区 Runtime sessionId 缓存 60 秒，流重连时不重复打绑定查询接口；登出时随 Hub 重置清空。
    const cached = bindingSessionCache.get(item.workspaceId)
    if (cached && cached.expiresAt > Date.now()) {
      return { adapter: createSessionNexumAdapter(item.workspaceId), sessionId: cached.sessionId }
    }
    const binding = await getSessionBindingRequest(item.workspaceId, { skipGlobalLoading: true })
    bindingSessionCache.set(item.workspaceId, { sessionId: binding.sessionId, expiresAt: Date.now() + WORKSPACE_BINDING_CACHE_TTL_MS })
    return { adapter: createSessionNexumAdapter(item.workspaceId), sessionId: binding.sessionId }
  }
  if (item.kind === 'QUICK' && item.conversationSessionId) {
    return {
      adapter: createQuickSessionNexumAdapter(item.conversationSessionId),
      sessionId: item.conversationSessionId,
    }
  }
  return undefined
}

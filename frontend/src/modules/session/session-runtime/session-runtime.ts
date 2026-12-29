import { shallowRef, type ShallowRef } from 'vue'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'

/**
 * 个人 Skill 同步在聊天运行时中的可观察状态。
 */
export interface SessionRuntimeSkillSyncState {
  readonly status: 'idle' | 'pending' | 'success' | 'error'
  readonly error?: string
}

/**
 * 一个可被布局层聊天运行时激活的项目或快速会话目标。
 */
export interface SessionRuntimeTarget {
  readonly key: string
  readonly sessionId: string
  readonly adapter: ChatProtocolAdapter
  /** 当前聊天面板在页面中的挂载槽位。 */
  readonly slotSelector?: string
  readonly title?: string
  readonly readOnly?: boolean
  /** 运行时不可编辑时展示给输入框的原因。 */
  readonly composerDisabledHint?: string
  /** 仅手动点击当前会话刷新时递增；普通切换会话保持默认 0，避免聊天 Web Component 重建。 */
  readonly manualReloadToken?: number
  readonly skillSyncState?: SessionRuntimeSkillSyncState
}

/**
 * 目标激活时发放的生命周期凭据。
 */
export interface SessionRuntimeActivation {
  readonly key: string
  readonly sessionId: string
  readonly token: number
}

/**
 * 目标没有激活时抛出的可恢复错误。
 */
export class SessionRuntimeInactiveError extends Error {
  /**
   * 创建统一的未激活运行时错误。
   */
  constructor() {
    super('聊天运行时未激活')
    this.name = 'SessionRuntimeInactiveError'
  }
}

/**
 * 运行时对外暴露的目标注册与生命周期操作。
 */
export interface SessionRuntime {
  readonly activeTarget: ShallowRef<SessionRuntimeTarget | null>
  activate(target: SessionRuntimeTarget): SessionRuntimeActivation
  deactivate(): void
  isCurrent(activation: SessionRuntimeActivation): boolean
}

const REQUIRED_ADAPTER_METHODS = new Set([
  'loadHistory',
  'loadState',
  'subscribeEvents',
  'listSkills',
  'sendMessage',
  'replyPermission',
  'replyQuestion',
  'cancelQuestion',
  'cancelRun',
  'continueRun',
])

/**
 * 创建只保留一个当前目标的聊天运行时注册表。
 *
 * @return 可激活、停用和校验目标生命周期的运行时
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
export function createSessionRuntime(): SessionRuntime {
  const activeTarget = shallowRef<SessionRuntimeTarget | null>(null)
  let token = 0

  /**
   * 激活最新的聊天目标并使旧生命周期失效。
   *
   * @param target 要激活的聊天目标
   * @return 当前目标的生命周期凭据
   */
  function activate(target: SessionRuntimeTarget): SessionRuntimeActivation {
    token += 1
    activeTarget.value = target
    return { key: target.key, sessionId: target.sessionId, token }
  }

  /**
   * 清除前台聊天目标，但不向 Runtime 发送取消任务请求。
   *
   * @return 无返回值
   */
  function deactivate(): void {
    token += 1
    activeTarget.value = null
  }

  /**
   * 判断异步回调是否仍属于当前聊天目标。
   *
   * @param activation 待校验的生命周期凭据
   * @return 回调仍可更新当前目标时返回 true
   */
  function isCurrent(activation: SessionRuntimeActivation): boolean {
    const target = activeTarget.value
    if (!target) return false
    return activation.token === token
      && activation.key === target.key
      && activation.sessionId === target.sessionId
  }

  return { activeTarget, activate, deactivate, isCurrent }
}

/**
 * 创建稳定的 adapter 代理，将协议调用动态转发到当前目标。
 *
 * @param runtime 当前聊天运行时
 * @return 不随目标切换而改变引用的协议适配器
 * @author lvdaxianer@yeah.net
 * @date 2026-12-27
 */
export function createSessionRuntimeAdapter(runtime: SessionRuntime): ChatProtocolAdapter {
  return new Proxy({} as ChatProtocolAdapter, {
    get(_target, property: string | symbol) {
      if (typeof property !== 'string') return undefined
      const adapter = runtime.activeTarget.value?.adapter
      const method = adapter?.[property as keyof ChatProtocolAdapter]
      if (typeof method === 'function') return (...args: unknown[]) => Reflect.apply(method, adapter, args)
      if (!REQUIRED_ADAPTER_METHODS.has(property)) return undefined
      if (property === 'subscribeEvents') return inactiveEventStream
      return () => Promise.reject(new SessionRuntimeInactiveError())
    },
  })
}

/**
 * 应用级唯一聊天运行时。
 *
 * 布局层持有它，项目页和快速会话页只负责注册当前目标。
 */
export const sessionRuntime = createSessionRuntime()

/**
 * 应用级稳定 adapter 引用。
 *
 * 聊天 Web Component 只接收这一份引用，切换目标时由代理动态转发请求。
 */
export const sessionRuntimeAdapter = createSessionRuntimeAdapter(sessionRuntime)

/**
 * 让未激活的事件订阅在消费时以可识别错误结束。
 *
 * @return 永远不会产生事件的异步迭代器
 */
async function* inactiveEventStream(): AsyncIterable<never> {
  throw new SessionRuntimeInactiveError()
}

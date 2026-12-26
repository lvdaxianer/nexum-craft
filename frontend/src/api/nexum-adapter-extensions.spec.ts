import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { ChatProtocolAdapter } from 'nexum-ai/chat-surface'
import { apiClient } from '@/api'
import { createAuthenticatedChatAdapter } from '@/api/nexum-adapter'
import { withChatCompletionNotification } from '@/utils/chat-completion-notify'
import { withQuickSessionAutoTitle } from '@/modules/session/quick-session-adapter'
import { createSessionProgressHub } from '@/modules/session-focus/progress-hub'
import type { QuickSessionRecord } from '@/modules/session/quick-session-api'

// 会话级桥接基础地址：所有 /api/experimental/nexum 请求都应拼接到其后端路径下
const BASE_URL = 'http://localhost/api/v1/sessions/s1/nexum'
// Nexum 客户端校验 envelope meta.protocolVersion，必须与上游协议版本一致
const PROTOCOL_VERSION = 'nexum.runtime.v1'

/**
 * 构造带 Nexum 协议 envelope 的 JSON 响应。
 *
 * @param data 协议 data 载荷
 * @returns 标准 JSON 响应
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function nexumResponse(data: unknown): Response {
  return new Response(JSON.stringify({ data, meta: { protocolVersion: PROTOCOL_VERSION } }), {
    status: 200,
    headers: { 'content-type': 'application/json' },
  })
}

/**
 * 创建提供 1.3.0 扩展方法的底层适配器桩。
 *
 * @returns 带 vi.fn 方法桩的适配器与桩引用
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
function createExtensionAdapterStub() {
  // 两个扩展方法用独立 spy 记录调用，便于验证包装器未吞掉或重复调用底层方法
  const loadInteractions = vi.fn(async (_sessionID: string) => [{ id: 'interaction-1' }])
  const loadAttachmentLimits = vi.fn(async () => ({ maxFileBytes: 1024 }))
  const adapter = {
    loadInteractions,
    loadAttachmentLimits,
    sendMessage: async () => {},
    subscribeEvents: async function* () {},
  } as unknown as ChatProtocolAdapter
  return { adapter, loadInteractions, loadAttachmentLimits }
}

/**
 * 前端 nexum-ai 1.3.0 升级适配契约测试集合。
 *
 * 覆盖三个核心不变量：
 * 1. 依赖版本精确锁定 1.3.0，避免不同环境拉取到不同次版本；
 * 2. 默认适配器经认证 fetch 请求 1.3.0 扩展接口并正确解包 envelope；
 * 3. 上层所有适配器包装器不遮蔽新增的可选协议方法。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
describe('nexum-ai 1.3.0 frontend integration', () => {
  // 每个用例结束后清理全局 token 与 mock，避免认证态串扰
  afterEach(() => {
    apiClient.setAccessToken(null)
    vi.restoreAllMocks()
  })

  /**
   * 校验前端依赖声明精确锁定 nexum-ai 1.3.0。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('pins frontend nexum-ai to exact 1.3.0', () => {
    // 必须精确锁版本，禁止 ^ 或 ~ 导致运行时与前端 minor 版本漂移
    const packageJson = JSON.parse(
      readFileSync(resolve(process.cwd(), 'package.json'), 'utf8'),
    ) as { dependencies?: Record<string, string> }
    expect(packageJson.dependencies?.['nexum-ai']).toBe('1.3.0')
  })

  /**
   * 校验认证适配器能透传 1.3.0 新增的交互查询与附件上限查询，并命中正确桥接 URL。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('loads interactions and attachment limits through authenticated adapter', async () => {
    // 模拟已登录态，验证默认适配器发起请求时仍经过 createAuthenticatedFetch
    apiClient.setAccessToken('test-access-token')
    // 字段与上游 NexumAttachmentLimits 一一对应：
    // 单文件 100 MiB、批量 256 MiB、单批最多 10 个附件、内联图片 20 MiB
    // 数值取自 1.3.0 默认限制常量，便于核对 UI 读取到的快照
    // 后续若平台调整默认限制，只需同步此测试快照
    // 所有值均为正整数，可通过 JSON 原样序列化往返
    const limits = {
      maxFileBytes: 104857600, maxBatchBytes: 268435456, maxAttachments: 10, maxInlineImageBytes: 20971520,
    }
    // 按 1.3.0 真实请求后缀分流响应，未预期路径一律返回 404 以便暴露错误拼接
    const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
      const url = String(input)
      if (url.endsWith('/attachment-limits')) return nexumResponse(limits)
      if (url.endsWith('/interactions')) return nexumResponse([{ id: 'interaction-9', status: 'pending' }])
      return new Response('{}', { status: 404 })
    })

    const adapter = createAuthenticatedChatAdapter(BASE_URL, fetchMock as typeof fetch)
    // 先确认方法存在，再断言解包 data 后的业务返回值
    expect(typeof adapter.loadInteractions).toBe('function')
    expect(typeof adapter.loadAttachmentLimits).toBe('function')
    await expect(adapter.loadInteractions?.('session-1')).resolves.toEqual([{ id: 'interaction-9', status: 'pending' }])
    await expect(adapter.loadAttachmentLimits?.()).resolves.toEqual(limits)

    // 校验实际请求落在 Spring 桥接前缀加 /api/experimental/nexum 白名单路径上
    const requestedUrls = fetchMock.mock.calls.map((call) => String(call[0]))
    expect(requestedUrls).toContain(`${BASE_URL}/api/experimental/nexum/session/session-1/interactions`)
    expect(requestedUrls).toContain(`${BASE_URL}/api/experimental/nexum/attachment-limits`)
  })

  /**
   * 校验快速会话自动命名、完成通知与进度中心三类适配器包装器保留扩展方法透传。
   *
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('preserves extension methods through quick session, notify and progress hub wrappers', async () => {
    // 三类包装器都只覆写 sendMessage 或 subscribeEvents，必须原样保留扩展方法引用
    const stub = createExtensionAdapterStub()
    const quickWrapped = withQuickSessionAutoTitle(
      'session-1',
      { id: 'session-1', title: '新会话', titleSource: 'DEFAULT' } as unknown as QuickSessionRecord,
      stub.adapter,
    )
    const notifyWrapped = withChatCompletionNotification(stub.adapter, { title: '完成' })
    const hub = createSessionProgressHub({ resolveConnection: () => undefined, onPatch: () => {} })
    const hubWrapped = hub.wrapAdapterWithTap('session-1', stub.adapter)

    try {
      // 三个包装后的适配器均应返回与底层桩一致的解包结果
      for (const wrapped of [quickWrapped, notifyWrapped, hubWrapped]) {
        await expect(wrapped.loadInteractions?.('session-1')).resolves.toEqual([{ id: 'interaction-1' }])
        await expect(wrapped.loadAttachmentLimits?.()).resolves.toEqual({ maxFileBytes: 1024 })
      }
      // 底层方法调用次数应与包装器层数严格一一对应，证明未被重复包装或绕过
      expect(stub.loadInteractions).toHaveBeenCalledTimes(3)
      expect(stub.loadAttachmentLimits).toHaveBeenCalledTimes(3)
    } finally {
      // 无论断言成败都释放进度中心资源，避免后台流句柄泄漏到后续用例
      hub.dispose()
    }
  })
})

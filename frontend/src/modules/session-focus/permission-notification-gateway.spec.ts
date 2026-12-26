import { afterEach, describe, expect, it, vi } from 'vitest'
import { resolveNexumBaseUrl } from '@/api/nexum-url'
import { apiClient } from '@/api'
import { createSessionNexumAdapter } from '@/modules/session/api'
import { listSessionPendingPermissions } from './permission-notification-gateway'

vi.mock('@/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/api')>()
  return {
    ...actual,
    apiClient: { ...actual.apiClient, getAccessToken: vi.fn(() => 'token-1'), notifyAuthenticationLost: vi.fn() },
  }
})

/**
 * 测试工作区与快速会话目标常量。
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */

const WS_TARGET = { kind: 'WORKSPACE', workspaceId: 'ws-1', projectId: 'p-1' } as const
const QUICK_TARGET = { kind: 'QUICK', conversationSessionId: 'quick-1' } as const

  /**
   * 构造带 Nexum 协议 envelope 的 JSON 响应。
   * @param data 协议 data 载荷
   * @returns Response 实例
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */

function envelope(data: unknown): Response {
  return new Response(JSON.stringify({ data, meta: { protocolVersion: 'nexum.runtime.v1' } }), {
    status: 200, headers: { 'content-type': 'application/json' },
  })
}

    /**
   * 权限 pending 补偿查询网关与原生授权回复契约测试集合。
   * 通过注入伪 fetch 与 stub 全局 fetch 验证真实请求 URL、认证头包装与 JSON body。
   * 同时覆盖异常分支：非 2xx 状态码、缺失 data 数组的 envelope 与超时挂起中断。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
describe('permission notification gateway', () => {
  afterEach(() => {
    vi.restoreAllMocks()
    vi.unstubAllGlobals()
  })

    /**
   * 验证工作区与快速会话两类桥接地址的拼接和响应字段规范化。
   * 输入混合了使用 id 的记录、使用 requestID 的记录、空 id 记录和非对象脏字符串。
   * 预期结果：URL 分别指向 session/nexum 与 nexum 桥接；只返回两条规范项且默认 reason 为空字符串。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('queries workspace and quick bridge permission endpoints and normalizes id/requestID fields', async () => {
    // 注入伪 fetch 避免真实网络请求，返回混合合法与非法字段的数据
    const fetchMock = vi.fn(async (_input: RequestInfo | URL, _init?: RequestInit) => envelope([
      { id: 'perm-1', sessionID: 'x', action: 'shell', resource: 'pwd', reason: '查看目录' },
      { requestID: 'perm-2', action: 'write', resource: '/tmp/a' },
      { id: '' },
      'bad-row',
    ]))

    const wsList = await listSessionPendingPermissions(WS_TARGET, 'rt-uuid-1', { fetcher: fetchMock as typeof fetch })
    const qList = await listSessionPendingPermissions(QUICK_TARGET, 'quick-1', { fetcher: fetchMock as typeof fetch })

    // 第一条请求必须走工作区 session/nexum 桥接的 Runtime sessionId 路径
    expect(fetchMock.mock.calls[0]?.[0]).toBe(
      `${resolveNexumBaseUrl('/api/v1/workspaces/ws-1/session/nexum')}/api/nexum/session/rt-uuid-1/permission`,
    )
    // 第二条请求必须走快速会话 nexum 桥接的平台 ID 路径
    expect(fetchMock.mock.calls[1]?.[0]).toBe(
      `${resolveNexumBaseUrl('/api/v1/sessions/quick-1/nexum')}/api/nexum/session/quick-1/permission`,
    )
    // 校验规范化后只保留 2 条合法记录，并统一映射 requestID/reason
    expect(wsList).toEqual([
      { requestID: 'perm-1', action: 'shell', resource: 'pwd', reason: '查看目录' },
      { requestID: 'perm-2', action: 'write', resource: '/tmp/a', reason: '' },
    ])
    // 快速会话路径返回的列表同样保留 2 条有效项
    expect(qList).toHaveLength(2)
    expect(apiClient.getAccessToken).toHaveBeenCalled()
  })

    /**
   * 验证异常与超时路径一律 reject 而不返回空数组冒充无 pending。
   * 分别模拟 HTTP 503、缺少 data 数组的 200 响应，以及仅在外部 abort 时 reject 的挂起 fetch。
   * 预期结果：前两者直接抛错；第三种在配置 timeoutMs 后被 AbortController 中断 reject。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('rejects on non-2xx or invalid envelope and times out hanging requests', async () => {
    // 分别模拟 HTTP 503 与缺少 data 字段的非法 200 envelope
    const notOk = vi.fn(async (_input: RequestInfo | URL) => new Response('fail', { status: 503 }))
    await expect(listSessionPendingPermissions(WS_TARGET, 'rt-1', { fetcher: notOk as typeof fetch })).rejects.toThrow()

    const badEnvelope = vi.fn(async (_input: RequestInfo | URL) => new Response(JSON.stringify({ meta: {} }), { status: 200 }))
    await expect(listSessionPendingPermissions(WS_TARGET, 'rt-1', { fetcher: badEnvelope as typeof fetch })).rejects.toThrow()

    // 模拟永远挂起直到 signal abort 的 fetch，验证内部超时生效
    const hanging = vi.fn((_url: RequestInfo | URL, init?: RequestInit) => new Promise<Response>((_resolve, reject) => {
      init?.signal?.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')), { once: true })
    }))
    await expect(listSessionPendingPermissions(
      WS_TARGET, 'rt-1', { fetcher: hanging as typeof fetch, timeoutMs: 40 },
    )).rejects.toBeDefined()
  })

    /**
   * 验证原生 adapter.replyPermission 与后端桥接 reply 接口契约完全一致。
   * 调用参数为 sessionID、requestID 与 decision allow_once，通过真实 adapter 工厂发起。
   * 预期结果：POST 到 /api/nexum/session/{id}/permission/{requestID}/reply，body 精确为 { decision: allow_once }。
   * @author lvdaxianer@yeah.net
   * @date 2026-12-26
   */
  it('sends native replyPermission POST to the exact bridge reply URL with allow_once body', async () => {
    const fetchMock = vi.fn(async (_input: RequestInfo | URL, _init?: RequestInit) => envelope('allow_once'))
    // stub 全局 fetch，验证默认 createAuthenticatedFetch 包装链路
    vi.stubGlobal('fetch', fetchMock)

    await createSessionNexumAdapter('ws-1').replyPermission({
      sessionID: 'rt-uuid-1', requestID: 'req-99', decision: 'allow_once',
    })

    // 校验 URL、HTTP 方法与 JSON body 完全符合用户提供的协议契约
    const url = String(fetchMock.mock.calls[0]?.[0])
    expect(url).toBe(
      `${resolveNexumBaseUrl('/api/v1/workspaces/ws-1/session/nexum')}/api/nexum/session/rt-uuid-1/permission/req-99/reply`,
    )
    const init = fetchMock.mock.calls[0]?.[1]
    expect(init?.method?.toUpperCase()).toBe('POST')
    expect(JSON.parse(String(init?.body))).toEqual({ decision: 'allow_once' })
  })
})

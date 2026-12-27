import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiClient, ApiError } from './client'
import { HttpApiTransport } from './http-transport'

describe('HttpApiTransport', () => {
  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
  })

  it('builds JSON requests with credentials and query parameters', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ code: 'OK', message: '操作成功', data: { id: 'user-1' } }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    )
    vi.stubGlobal('fetch', fetchMock)
    const client = new ApiClient(new HttpApiTransport('https://backend.example/api/v1'))
    client.setAccessToken('access-token')

    const response = await client.post<{ id: string }>('/auth/me', { enabled: true }, { query: { page: 1 } })

    expect(response).toEqual({ id: 'user-1' })

    expect(fetchMock).toHaveBeenCalledWith(
      'https://backend.example/api/v1/auth/me?page=1',
      expect.objectContaining({
        method: 'POST',
        credentials: 'include',
        body: '{"enabled":true}',
      }),
    )
    const options = fetchMock.mock.calls[0][1]
    expect(options.headers.get('Authorization')).toBe('Bearer access-token')
    expect(options.headers.get('Content-Type')).toBe('application/json')
  })

  it('supports requests that explicitly skip the in-memory token', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(null, { status: 204 }),
    )
    vi.stubGlobal('fetch', fetchMock)
    const client = new ApiClient(new HttpApiTransport())
    client.setAccessToken('access-token')

    await client.post('/auth/refresh', undefined, { skipAuth: true })

    const options = fetchMock.mock.calls[0][1]
    expect(options.headers.get('Authorization')).toBeNull()
  })

  it('unwraps an empty collection from the success envelope', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ code: 'OK', message: '操作成功', data: [] }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    ))

    await expect(new HttpApiTransport().request<string[]>({ method: 'GET', path: '/projects' }))
      .resolves.toEqual([])
  })

  it('preserves a null business value from the success envelope', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ code: 'OK', message: '操作成功', data: null }), {
        status: 200,
        headers: { 'Content-Type': 'application/json' },
      }),
    ))

    await expect(new HttpApiTransport().request<null>({ method: 'DELETE', path: '/projects/project-1' }))
      .resolves.toBeNull()
  })

  it('sends FormData without overriding the multipart boundary', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)
    const client = new ApiClient(new HttpApiTransport())
    const form = new FormData()
    form.set('name', '代码审查助手')
    form.set('file', new File(['SKILL.md'], 'skill.zip', { type: 'application/zip' }))

    await client.post('/skills', form)

    const options = fetchMock.mock.calls[0][1]
    expect(options.body).toBe(form)
    expect(options.headers.get('Content-Type')).toBeNull()
  })

  it('maps structured backend errors to ApiError', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({
        errorCode: 'SESSION_INVALID',
        message: '会话无效',
        traceId: 'trace-1',
      }), {
        status: 401,
        headers: { 'Content-Type': 'application/json' },
      }),
    ))

    await expect(new HttpApiTransport().request({ method: 'GET', path: '/auth/me' }))
      .rejects.toEqual(expect.objectContaining({
        status: 401,
        code: 'SESSION_INVALID',
        message: '会话无效',
      } satisfies Partial<ApiError>))
  })

  it('preserves safe structured error details for field-level feedback', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({
        errorCode: 'GIT_CREDENTIAL_INVALID',
        message: 'Git 凭据参数无效',
        traceId: 'trace-git',
        details: { field: 'matchPrefix' },
      }), {
        status: 400,
        headers: { 'Content-Type': 'application/json' },
      }),
    ))

    await expect(new HttpApiTransport().request({ method: 'POST', path: '/account/git-credentials' }))
      .rejects.toEqual(expect.objectContaining({
        code: 'GIT_CREDENTIAL_INVALID',
        details: { field: 'matchPrefix' },
      } satisfies Partial<ApiError>))
  })

  it('uses the safe probe detail as the model form error message', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(
      new Response(JSON.stringify({
        errorCode: 'MODEL_PROBE_FAILED',
        message: '模型探测失败',
        traceId: 'trace-probe',
        details: { probeStatus: 'unreachable', probeMessage: '服务地址不可达' },
      }), {
        status: 400,
        headers: { 'Content-Type': 'application/json' },
      }),
    ))

    await expect(new HttpApiTransport().request({ method: 'POST', path: '/models' }))
      .rejects.toEqual(expect.objectContaining({
        status: 400,
        code: 'MODEL_PROBE_FAILED',
        message: '服务地址不可达',
      } satisfies Partial<ApiError>))
  })

  it('aborts a request that exceeds the transport deadline and exposes a timeout error', async () => {
    vi.useFakeTimers()
    const fetchMock = vi.fn((_input: RequestInfo | URL, init?: RequestInit) => new Promise<Response>((_resolve, reject) => {
      init?.signal?.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')), { once: true })
    }))
    vi.stubGlobal('fetch', fetchMock)

    const request = new HttpApiTransport().request({ method: 'PATCH', path: '/workspaces/workspace-1/name' })
    const rejection = expect(request).rejects.toEqual(expect.objectContaining({
      status: 408,
      code: 'REQUEST_TIMEOUT',
      message: '请求超时，请稍后重试。',
    } satisfies Partial<ApiError>))
    await vi.advanceTimersByTimeAsync(10_000)

    await rejection
    expect(fetchMock.mock.calls[0]?.[1]?.signal).toHaveProperty('aborted', true)
  })

  it('honors a per-request deadline for slow session creation', async () => {
    vi.useFakeTimers()
    const fetchMock = vi.fn((_input: RequestInfo | URL, init?: RequestInit) => new Promise<Response>((_resolve, reject) => {
      init?.signal?.addEventListener('abort', () => reject(new DOMException('Aborted', 'AbortError')), { once: true })
    }))
    vi.stubGlobal('fetch', fetchMock)

    const request = new HttpApiTransport().request({
      method: 'POST',
      path: '/sessions',
      timeoutMs: 60_000,
    })
    const rejection = expect(request).rejects.toEqual(expect.objectContaining({
      status: 408,
      code: 'REQUEST_TIMEOUT',
    } satisfies Partial<ApiError>))

    await vi.advanceTimersByTimeAsync(59_999)
    expect(fetchMock.mock.calls[0]?.[1]?.signal).toHaveProperty('aborted', false)
    await vi.advanceTimersByTimeAsync(1)
    await rejection
    expect(fetchMock.mock.calls[0]?.[1]?.signal).toHaveProperty('aborted', true)
  })

  it('preserves a caller cancellation instead of misclassifying it as a timeout', async () => {
    const abortError = new DOMException('Aborted by caller', 'AbortError')
    const controller = new AbortController()
    const fetchMock = vi.fn((_input: RequestInfo | URL, init?: RequestInit) => new Promise<Response>((_resolve, reject) => {
      init?.signal?.addEventListener('abort', () => reject(abortError), { once: true })
    }))
    vi.stubGlobal('fetch', fetchMock)

    const request = new HttpApiTransport().request({
      method: 'PATCH',
      path: '/workspaces/workspace-1/name',
      signal: controller.signal,
    })
    controller.abort()

    await expect(request).rejects.toBe(abortError)
  })

  it('maps a network failure to a retryable Chinese API error', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    await expect(new HttpApiTransport().request({ method: 'PATCH', path: '/workspaces/workspace-1/name' }))
      .rejects.toEqual(expect.objectContaining({
        status: 0,
        code: 'NETWORK_ERROR',
        message: '无法连接服务，请检查服务是否运行后重试。',
      } satisfies Partial<ApiError>))
  })
})

import { ApiError, type ApiRequest, type ApiTransport } from './client'
import { asApiRecord, unwrapApiSuccessResponse } from './response'

const DEFAULT_BASE_URL = '/api/v1'

const isDevRuntime = import.meta.env.MODE === 'development'

/**
 * 开发环境下模拟网络延迟，便于观察骨架屏等加载态；生产与测试环境始终为 0。
 * @return  artificial delay in milliseconds
 */
function resolveDevDelayMs() {
  if (!isDevRuntime) return 0
  const value = Number(import.meta.env.VITE_API_DELAY_MS || 0)
  return Number.isFinite(value) && value > 0 ? value : 0
}

function buildUrl(baseUrl: string, request: ApiRequest) {
  const normalizedBase = baseUrl.replace(/\/$/, '')
  const normalizedPath = request.path.startsWith('/') ? request.path : `/${request.path}`
  const url = new URL(`${normalizedBase}${normalizedPath}`, window.location.origin)
  Object.entries(request.query ?? {}).forEach(([key, value]) => {
    if (value !== undefined) url.searchParams.set(key, String(value))
  })
  return url.toString()
}

/**
 * 生产 HTTP API 传输器，统一处理 JSON、Cookie credentials 和业务错误。
 * @param baseUrl API 前缀，例如 `/api/v1` 或 `https://backend/api/v1`
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
export class HttpApiTransport implements ApiTransport {
  constructor(private readonly baseUrl = DEFAULT_BASE_URL) {}

  async request<TResponse>(request: ApiRequest) {
    const devDelayMs = resolveDevDelayMs()
    if (devDelayMs > 0) await new Promise((resolve) => window.setTimeout(resolve, devDelayMs))
    const headers = new Headers({ Accept: 'application/json', ...request.headers })
    const hasBody = request.body !== undefined
    const isMultipart = typeof FormData !== 'undefined' && request.body instanceof FormData
    if (hasBody && !isMultipart && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json')

    const response = await fetch(buildUrl(this.baseUrl, request), {
      method: request.method,
      headers,
      credentials: 'include',
      body: hasBody
        ? isMultipart ? request.body as FormData : JSON.stringify(request.body)
        : undefined,
      signal: request.signal,
    })
    const payload = await readPayload(response)
    if (!response.ok) {
      const errorPayload = asApiRecord(payload)
      const details = asApiRecord(errorPayload?.details)
      const probeMessage = typeof details?.probeMessage === 'string'
        ? details.probeMessage
        : undefined
      throw new ApiError(
        response.status,
        typeof errorPayload?.errorCode === 'string' ? errorPayload.errorCode : `HTTP_${response.status}`,
        probeMessage ?? (typeof errorPayload?.message === 'string' ? errorPayload.message : '请求失败'),
      )
    }
    if (payload === null) return null as TResponse
    try {
      return unwrapApiSuccessResponse<TResponse>(payload)
    } catch {
      throw new ApiError(response.status, 'INVALID_RESPONSE', 'API 成功响应结构无效')
    }
  }
}

async function readPayload(response: Response): Promise<unknown> {
  if (response.status === 204) return null
  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.includes('application/json')) return null
  return await response.json() as unknown
}

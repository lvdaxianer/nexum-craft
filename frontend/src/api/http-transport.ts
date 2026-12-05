import { ApiError, type ApiRequest, type ApiTransport } from './client'

const DEFAULT_BASE_URL = '/api/v1'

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
    })
    const payload = await readPayload(response)
    if (!response.ok) {
      const probeMessage = typeof payload?.details?.probeMessage === 'string'
        ? payload.details.probeMessage
        : undefined
      throw new ApiError(
        response.status,
        payload?.errorCode ?? `HTTP_${response.status}`,
        probeMessage ?? payload?.message ?? '请求失败',
      )
    }
    return payload as TResponse
  }
}

async function readPayload(response: Response): Promise<Record<string, any> | null> {
  if (response.status === 204) return null
  const contentType = response.headers.get('content-type') ?? ''
  if (!contentType.includes('application/json')) return null
  return await response.json() as Record<string, any>
}
